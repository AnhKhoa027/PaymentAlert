package vn.paymentalert.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import javax.net.ssl.HttpsURLConnection

private const val MAX_AVATAR_BYTES = 512 * 1024
private const val AVATAR_TIMEOUT_MS = 5_000
private const val MAX_AVATAR_PX = 256

private val avatarCache = LruCache<String, Bitmap>(4)

internal fun isTrustedGoogleAvatarUrl(rawUrl: String?): Boolean {
    if (rawUrl.isNullOrBlank()) return false
    val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.lowercase() ?: return false
    return host.endsWith(".googleusercontent.com") || host == "googleusercontent.com"
}

internal fun userInitials(displayName: String?): String {
    val parts = displayName.orEmpty().trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "PA"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "${parts.first().first()}${parts.last().first()}".uppercase()
    }
}

internal suspend fun loadGoogleAvatarBitmap(rawUrl: String?): Bitmap? {
    if (!isTrustedGoogleAvatarUrl(rawUrl)) return null
    val url = rawUrl!!
    avatarCache.get(url)?.let { return it }
    return withContext(Dispatchers.IO) {
        var connection: HttpsURLConnection? = null
        try {
            val parsed = URI(url).toURL()
            connection = (parsed.openConnection() as? HttpsURLConnection) ?: return@withContext null
            connection.instanceFollowRedirects = false
            connection.connectTimeout = AVATAR_TIMEOUT_MS
            connection.readTimeout = AVATAR_TIMEOUT_MS
            connection.requestMethod = "GET"
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            val contentType = connection.contentType.orEmpty().lowercase()
            if (!contentType.startsWith("image/")) return@withContext null
            val bytes = connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_AVATAR_BYTES) return@withContext null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            if (maxDim <= 0) return@withContext null
            var sample = 1
            while (maxDim / sample > MAX_AVATAR_PX * 2) sample *= 2
            val decode = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decode) ?: return@withContext null
            avatarCache.put(url, bitmap)
            bitmap
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
