package vn.paymentalert.app.data.remote

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.Strictness
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import vn.paymentalert.engine.model.EntitlementSnapshot
import vn.paymentalert.engine.model.EntitlementState
import java.io.BufferedReader
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.util.UUID

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Error(
        val code: String,
        val messageVi: String,
        val httpStatus: Int? = null,
        val retryable: Boolean = false,
    ) : ApiResult<Nothing>
}

enum class AccountDeletionStatus { PENDING, PROCESSING, COMPLETED }

enum class SupportTopic(val category: String, val label: String) {
    SETUP("setup", "Cần hướng dẫn cài đặt"),
    SPEECH("speech", "Cần hỗ trợ giọng đọc"),
    BILLING("billing", "Cần hỗ trợ về thuê bao"),
    ACCOUNT("account", "Cần hỗ trợ về tài khoản"),
    BUG("bug", "Cần hỗ trợ về lỗi ứng dụng"),
}

/**
 * Lightweight HTTPS client for PaymentAlert backend `/v1` entitlement & subscription APIs.
 * - Sends ONLY Firebase ID token and billing verification metadata (NEVER raw bank notifications).
 * - Rejects non-HTTPS endpoints outside explicit local development emulator hosts.
 * - Fails closed on any network, HTTP, or parsing error.
 */
class EntitlementApiClient(
    private val baseUrlProvider: () -> String,
    private val allowLocalHttpForDebug: Boolean = false,
    private val connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    private val readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS,
    private val maxGetAttempts: Int = DEFAULT_MAX_GET_ATTEMPTS,
    private val retryDelayMs: Long = DEFAULT_RETRY_DELAY_MS,
    private val internetAvailable: () -> Boolean = { true },
    private val openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) {
    suspend fun fetchEntitlement(idToken: String): ApiResult<EntitlementSnapshot> =
        request("GET", "/v1/entitlement", idToken, null) { status, body ->
            if (status != 200) return@request null
            val response = parseObject(body) ?: return@request null
            if (response.has("entitlement")) return@request null
            parseBoundEntitlement(body, response)
        }

    internal suspend fun synchronizeAccount(idToken: String): ApiResult<EntitlementSnapshot> {
        val result = request("PUT", "/v1/account", idToken, """{"autoTrial":true}""") { status, body ->
            if (status != 200) return@request null
            val response = parseObject(body) ?: return@request null
            val uid = response.stringField("uid")?.takeIf { it.isNotBlank() && it.length <= 128 }
                ?: return@request null
            val entitlement = response.get("entitlement")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return@request null
            if (entitlement.stringField("uid") != uid) return@request null
            val snapshot = parseBoundEntitlement(body, entitlement) ?: return@request null
            val trial = response.get("trial")
            val trialStart = if (snapshot.state == EntitlementState.TRIAL_ACTIVE && trial != null && !trial.isJsonNull) {
                val period = trial.takeIf { it.isJsonObject }?.asJsonObject ?: return@request null
                val serverTime = snapshot.lastSyncedAtUtcMs ?: return@request null
                val start = period.longField("activatedAtMs")?.takeIf { it in 1..serverTime } ?: return@request null
                val end = period.longField("expiresAtMs") ?: return@request null
                if (end <= serverTime || end != snapshot.validUntilUtcMs) return@request null
                start
            } else null
            snapshot.copy(trialStartedAtUtcMs = trialStart)
        }
        if (result is ApiResult.Error) {
            if (result.httpStatus == 404 && result.code == "NOT_FOUND") return fetchEntitlement(idToken)
            if (result.httpStatus == 503 && result.code == "CAPABILITY_UNAVAILABLE") {
                val current = fetchEntitlement(idToken)
                return if (current is ApiResult.Success && current.data.state == EntitlementState.TRIAL_ELIGIBLE) {
                    result
                } else current
            }
        }
        return result
    }

    suspend fun activateTrial(idToken: String): ApiResult<EntitlementSnapshot> =
        requestEntitlement(method = "POST", path = "/v1/trial/activate", idToken = idToken, jsonBody = "{}")

    suspend fun requestAccountDeletion(idToken: String): ApiResult<AccountDeletionStatus> =
        request("POST", "/v1/account/deletion-requests", idToken, "{}") { status, body ->
            if (status != 202) return@request null
            val name = parseObject(body)?.stringField("status") ?: return@request null
            AccountDeletionStatus.entries.firstOrNull { it.name == name }
        }

    suspend fun submitSupport(
        idToken: String,
        topic: SupportTopic,
        appVersion: String,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): ApiResult<String> {
        val body = JsonObject().apply {
            addProperty("category", topic.category)
            addProperty("message", topic.label)
            addProperty("appVersion", appVersion)
        }.toString()
        return request("POST", "/v1/support", idToken, body, idempotencyKey) { status, response ->
            if (status != 201) return@request null
            val ticket = parseObject(response) ?: return@request null
            when (ticket.stringField("status")) {
                "OPEN", "IN_REVIEW", "CLOSED" -> Unit
                else -> return@request null
            }
            val ticketId = ticket.stringField("ticketId") ?: return@request null
            if (ticketId.length != 36) return@request null
            runCatching { UUID.fromString(ticketId).toString() }.getOrNull()?.takeIf { it == ticketId }
        }
    }

    suspend fun verifyPurchase(
        idToken: String,
        purchaseToken: String,
        productId: String,
        packageName: String,
    ): ApiResult<EntitlementSnapshot> {
        val safeBody = JsonObject().apply {
            addProperty("purchaseToken", purchaseToken)
            addProperty("productId", productId)
            addProperty("packageName", packageName)
        }.toString()
        return request("POST", "/v1/purchases/verify", idToken, safeBody) { status, body ->
            if (status != 200) return@request null
            val response = parseObject(body) ?: return@request null
            if (response.booleanField("verified") != true) return@request null
            val entitlement = response.get("entitlement")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return@request null
            parseBoundEntitlement(body, entitlement)
        }
    }

    private fun parseBoundEntitlement(body: String, record: JsonObject): EntitlementSnapshot? {
        val uid = record.stringField("uid")?.takeIf { it.isNotBlank() && it.length <= 128 } ?: return null
        val revision = record.longField("revision")?.takeIf { it in 0..9_007_199_254_740_991L } ?: return null
        return parseEntitlementJson(body)?.copy(ownerUid = uid, revision = revision)
    }

    private suspend fun requestEntitlement(
        method: String,
        path: String,
        idToken: String,
        jsonBody: String?,
    ): ApiResult<EntitlementSnapshot> =
        request(method, path, idToken, jsonBody) { _, body -> parseEntitlementJson(body) }

    private suspend fun <T> request(
        method: String,
        path: String,
        idToken: String,
        jsonBody: String?,
        idempotencyKey: String? = null,
        parseResponse: (Int, String) -> T?,
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val rawBase = baseUrlProvider().trim().trimEnd('/')
        if (rawBase.isBlank()) {
            return@withContext ApiResult.Error(
                code = "BACKEND_UNCONFIGURED",
                messageVi = "Chưa thể kết nối máy chủ. Vui lòng thử lại.",
            )
        }
        if (idToken.isBlank()) {
            return@withContext ApiResult.Error(
                code = "UNAUTHENTICATED",
                messageVi = "Vui lòng đăng nhập tài khoản trước khi xác minh quyền sử dụng.",
            )
        }

        val fullUrl = "$rawBase$path"
        if (!isAllowedEndpoint(rawBase, allowLocalHttpForDebug)) {
            return@withContext ApiResult.Error(
                code = "INSECURE_ENDPOINT",
                messageVi = "Chỉ cho phép kết nối HTTPS đến máy chủ xác minh.",
            )
        }

        if (!internetAvailable()) {
            return@withContext ApiResult.Error("OFFLINE", "Không có kết nối Internet.", retryable = true)
        }
        val attempts = if (method == "GET" || method == "PUT") maxGetAttempts.coerceIn(1, 3) else 1
        var lastError: ApiResult.Error? = null
        for (attempt in 1..attempts) {
            val result = executeOnce(method, fullUrl, idToken, jsonBody, idempotencyKey, parseResponse)
            if (result is ApiResult.Success) return@withContext result
            val err = result as ApiResult.Error
            lastError = err
            if (attempt < attempts && shouldRetry(method, err)) {
                if (retryDelayMs > 0L) delay(retryDelayMs * attempt)
                continue
            }
            return@withContext err
        }
        lastError ?: ApiResult.Error(
            code = "NETWORK_ERROR",
            messageVi = "Không thể kết nối máy chủ xác minh. Ứng dụng giữ nguyên trạng thái cache an toàn trong thời hạn cho phép.",
            retryable = true,
        )
    }

    private fun shouldRetry(method: String, error: ApiResult.Error): Boolean {
        if (method != "GET" && method != "PUT") return false
        if (error.httpStatus == 401 || error.httpStatus == 403 || error.httpStatus == 429) return false
        if (error.code == "CAPABILITY_UNAVAILABLE") return false
        return error.retryable && (
            error.code == "NETWORK_TIMEOUT" ||
                error.code == "NETWORK_ERROR" ||
                error.httpStatus in TRANSIENT_HTTP_STATUSES
            )
    }

    private fun <T> executeOnce(
        method: String,
        fullUrl: String,
        idToken: String,
        jsonBody: String?,
        idempotencyKey: String?,
        parseResponse: (Int, String) -> T?,
    ): ApiResult<T> {
        var conn: HttpURLConnection? = null
        return try {
            conn = openConnection(URI(fullUrl).toURL())
            conn.apply {
                requestMethod = method
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Accept", "application/json")
                if (idempotencyKey != null) setRequestProperty("Idempotency-Key", idempotencyKey)
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
            if (code !in 200..299) {
                val error = parseObject(body)
                val serverCode = error?.stringField("code")
                val serverRetryable = error?.booleanField("retryable")
                val errCode = serverCode ?: when (code) {
                    429 -> "RATE_LIMITED"
                    in TRANSIENT_HTTP_STATUSES -> "BACKEND_UNAVAILABLE"
                    else -> "HTTP_$code"
                }
                val defaultMsg = when (errCode) {
                    "RATE_LIMITED" -> "Quá nhiều yêu cầu đến máy chủ xác minh. Vui lòng thử lại sau."
                    "BACKEND_UNAVAILABLE" -> "Máy chủ xác minh đang tạm bận hoặc đang khởi động lại. Vui lòng thử lại sau."
                    "CAPABILITY_UNAVAILABLE" -> "Máy chủ hiện chưa hỗ trợ thao tác này."
                    else -> "Không thể xác minh quyền thuê bao (mã $code)."
                }
                val errMsg = error?.stringField("message") ?: defaultMsg
                val retryable = serverRetryable ?: (code in TRANSIENT_HTTP_STATUSES && serverCode != "CAPABILITY_UNAVAILABLE")
                return ApiResult.Error(errCode, errMsg, code, retryable)
            }
            val data = parseResponse(code, body)
                ?: return ApiResult.Error(
                    code = "INVALID_RESPONSE",
                    messageVi = "Phản hồi từ máy chủ xác minh không hợp lệ.",
                    httpStatus = code,
                    retryable = false,
                )
            ApiResult.Success(data)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SocketTimeoutException) {
            ApiResult.Error(
                code = "NETWORK_TIMEOUT",
                messageVi = "Máy chủ xác minh phản hồi chậm (có thể đang khởi động lại). Ứng dụng giữ nguyên trạng thái cache an toàn trong thời hạn cho phép.",
                retryable = true,
            )
        } catch (_: IOException) {
            ApiResult.Error(
                code = "NETWORK_ERROR",
                messageVi = "Không thể kết nối máy chủ xác minh. Ứng dụng giữ nguyên trạng thái cache an toàn trong thời hạn cho phép.",
                retryable = true,
            )
        } catch (_: Exception) {
            ApiResult.Error(
                code = "NETWORK_ERROR",
                messageVi = "Không thể kết nối máy chủ xác minh. Ứng dụng giữ nguyên trạng thái cache an toàn trong thời hạn cho phép.",
                retryable = false,
            )
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        private val jsonDecoder = GsonBuilder().setStrictness(Strictness.STRICT).create()
        private const val MAX_CACHE_SECONDS = 7L * 24L * 3600L
        private const val DEFAULT_CONNECT_TIMEOUT_MS = 15_000
        private const val DEFAULT_READ_TIMEOUT_MS = 20_000
        private const val DEFAULT_MAX_GET_ATTEMPTS = 2
        private const val DEFAULT_RETRY_DELAY_MS = 400L
        private val TRANSIENT_HTTP_STATUSES = setOf(502, 503, 504)

        fun isAllowedEndpoint(url: String, allowLocalHttpForDebug: Boolean): Boolean {
            return try {
                val uri = URI(url)
                val scheme = uri.scheme?.lowercase() ?: return false
                val host = uri.host?.lowercase() ?: return false
                if (uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) return false
                when {
                    scheme == "https" -> true
                    allowLocalHttpForDebug && scheme == "http" && host in setOf("10.0.2.2", "127.0.0.1", "localhost") -> true
                    else -> false
                }
            } catch (_: Exception) {
                false
            }
        }

        fun parseEntitlementJson(json: String): EntitlementSnapshot? {
            val response = parseObject(json) ?: return null
            val entitlement = if (response.has("entitlement")) {
                response.get("entitlement").takeIf { it.isJsonObject }?.asJsonObject ?: return null
            } else response
            val stateName = entitlement.stringField("state") ?: return null
            val state = runCatching { EntitlementState.valueOf(stateName) }.getOrNull() ?: return null
            val serverTime = response.longField("serverTimeMs")?.takeIf { it > 0 } ?: return null
            val validUntil = entitlement.get("validUntilMs")?.takeUnless { it.isJsonNull }?.let {
                entitlement.longField("validUntilMs")?.takeIf { value -> value > 0 } ?: return null
            }
            val maxAgeSec = entitlement.longField("offlineCacheMaxAgeSec")?.takeIf { it >= 0 } ?: return null
            val autoRenewing = entitlement.get("autoRenewing")
                ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean ?: false
            return EntitlementSnapshot(
                state = state,
                validUntilUtcMs = validUntil,
                lastSyncedAtUtcMs = serverTime,
                maxOfflineCacheTtlMs = maxAgeSec.coerceAtMost(MAX_CACHE_SECONDS) * 1000L,
                autoRenewing = autoRenewing,
                productId = entitlement.stringField("productId"),
                subscriptionStartedAtUtcMs = entitlement.longField("startedAtMs")?.takeIf { it in 1..serverTime },
            )
        }

        private fun parseObject(json: String): JsonObject? = try {
            jsonDecoder.fromJson(json, JsonObject::class.java)
        } catch (_: JsonParseException) {
            null
        }

        private fun JsonObject.stringField(field: String): String? =
            get(field)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

        private fun JsonObject.longField(field: String): Long? =
            get(field)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asString?.toLongOrNull()

        private fun JsonObject.booleanField(field: String): Boolean? =
            get(field)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean
    }
}
