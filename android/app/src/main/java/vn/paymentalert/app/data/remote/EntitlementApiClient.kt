package vn.paymentalert.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.paymentalert.engine.model.EntitlementSnapshot
import vn.paymentalert.engine.model.EntitlementState
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URI

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Error(val code: String, val messageVi: String, val httpStatus: Int? = null) : ApiResult<Nothing>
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
) {
    suspend fun fetchEntitlement(idToken: String): ApiResult<EntitlementSnapshot> =
        requestEntitlement(method = "GET", path = "/v1/entitlement", idToken = idToken, jsonBody = null)

    suspend fun activateTrial(idToken: String): ApiResult<EntitlementSnapshot> =
        requestEntitlement(method = "POST", path = "/v1/trial/activate", idToken = idToken, jsonBody = "{}")

    suspend fun verifyPurchase(
        idToken: String,
        purchaseToken: String,
        productId: String,
        packageName: String,
    ): ApiResult<EntitlementSnapshot> {
        val safeBody = buildString {
            append('{')
            append("\"purchaseToken\":\"").append(escapeJson(purchaseToken)).append("\",")
            append("\"productId\":\"").append(escapeJson(productId)).append("\",")
            append("\"packageName\":\"").append(escapeJson(packageName)).append("\"")
            append('}')
        }
        return requestEntitlement(method = "POST", path = "/v1/purchases/verify", idToken = idToken, jsonBody = safeBody)
    }

    private suspend fun requestEntitlement(
        method: String,
        path: String,
        idToken: String,
        jsonBody: String?,
    ): ApiResult<EntitlementSnapshot> = withContext(Dispatchers.IO) {
        val rawBase = baseUrlProvider().trim().trimEnd('/')
        if (rawBase.isBlank()) {
            return@withContext ApiResult.Error(
                code = "BACKEND_UNCONFIGURED",
                messageVi = "Chưa cấu hình máy chủ xác minh (xem BLOCKERS.md B02).",
            )
        }
        if (idToken.isBlank()) {
            return@withContext ApiResult.Error(
                code = "UNAUTHENTICATED",
                messageVi = "Vui lòng đăng nhập tài khoản trước khi xác minh quyền sử dụng.",
            )
        }

        val fullUrl = "$rawBase$path"
        if (!isAllowedEndpoint(fullUrl, allowLocalHttpForDebug)) {
            return@withContext ApiResult.Error(
                code = "INSECURE_ENDPOINT",
                messageVi = "Chỉ cho phép kết nối HTTPS đến máy chủ xác minh.",
            )
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URI(fullUrl).toURL().openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Accept", "application/json")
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
                val errCode = extractStringField(body, "code") ?: "HTTP_$code"
                val errMsg = extractStringField(body, "message")
                    ?: "Không thể xác minh quyền thuê bao (mã $code)."
                return@withContext ApiResult.Error(errCode, errMsg, code)
            }
            val snapshot = parseEntitlementJson(body)
                ?: return@withContext ApiResult.Error(
                    code = "INVALID_RESPONSE",
                    messageVi = "Phản hồi từ máy chủ xác minh không hợp lệ.",
                    httpStatus = code,
                )
            ApiResult.Success(snapshot)
        } catch (_: Exception) {
            ApiResult.Error(
                code = "NETWORK_ERROR",
                messageVi = "Không thể kết nối máy chủ xác minh. Ứng dụng giữ nguyên trạng thái cache an toàn trong thời hạn cho phép.",
            )
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        fun isAllowedEndpoint(url: String, allowLocalHttpForDebug: Boolean): Boolean {
            return try {
                val uri = URI(url)
                val scheme = uri.scheme?.lowercase() ?: return false
                val host = uri.host?.lowercase() ?: return false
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
            // Supports both flat GET /v1/entitlement and wrapped { entitlement: { ... }, serverTimeMs }
            val stateName = extractStringField(json, "state") ?: return null
            val state = runCatching { EntitlementState.valueOf(stateName) }.getOrNull() ?: return null
            val validUntil = extractLongField(json, "validUntilMs")
            val serverTime = extractLongField(json, "serverTimeMs") ?: return null
            val maxAgeSec = extractLongField(json, "offlineCacheMaxAgeSec")
                ?: (EntitlementSnapshot.DEFAULT_MAX_OFFLINE_CACHE_TTL_MS / 1000L)
            val autoRenewing = extractBooleanField(json, "autoRenewing") ?: false
            val productId = extractStringField(json, "productId")
            return EntitlementSnapshot(
                state = state,
                validUntilUtcMs = validUntil,
                lastSyncedAtUtcMs = serverTime,
                maxOfflineCacheTtlMs = (maxAgeSec.coerceIn(60L, 7L * 24L * 3600L)) * 1000L,
                autoRenewing = autoRenewing,
                productId = productId,
            )
        }

        private fun escapeJson(value: String): String = buildString(value.length) {
            for (ch in value) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }

        private fun extractStringField(json: String, field: String): String? {
            val regex = Regex(""""$field"\s*:\s*"((?:\\.|[^"\\])*)"""")
            val match = regex.find(json) ?: return null
            return match.groupValues[1].replace("\\\"", "\"").replace("\\\\", "\\")
        }

        private fun extractLongField(json: String, field: String): Long? {
            val regex = Regex(""""$field"\s*:\s*(-?\d+)""")
            return regex.find(json)?.groupValues?.get(1)?.toLongOrNull()
        }

        private fun extractBooleanField(json: String, field: String): Boolean? {
            val regex = Regex(""""$field"\s*:\s*(true|false)""")
            return regex.find(json)?.groupValues?.get(1)?.toBooleanStrictOrNull()
        }
    }
}
