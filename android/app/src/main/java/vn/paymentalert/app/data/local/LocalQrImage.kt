package vn.paymentalert.app.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

internal class LocalQrImage(private val context: Context) {
    private val file = AtomicFile(File(context.filesDir, "payment-qr"))

    fun load(): Bitmap? {
        val stream = try {
            file.openRead()
        } catch (_: FileNotFoundException) {
            return null
        }
        return stream.use { decode(readImageBytes(it)) } ?: throw IOException("Invalid saved QR image")
    }

    fun replace(uri: Uri): Bitmap? {
        if (uri.scheme != "content") return null
        val bytes = context.contentResolver.openInputStream(uri)?.use(::readImageBytes) ?: return null
        val bitmap = decode(bytes) ?: return null
        val output = file.startWrite()
        try {
            output.write(bytes)
            file.finishWrite(output)
        } catch (error: IOException) {
            file.failWrite(output)
            throw error
        }
        return bitmap
    }

    fun remove() {
        file.delete()
        if (file.baseFile.exists()) throw IOException("Unable to remove QR image")
    }

    private fun decode(bytes: ByteArray?): Bitmap? {
        if (bytes == null) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (!hasSupportedDimensions(bounds.outWidth, bounds.outHeight)) return null
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    companion object {
        const val MAX_BYTES = 5 * 1024 * 1024
        private const val MAX_DIMENSION = 2048

        fun hasSupportedDimensions(width: Int, height: Int): Boolean =
            width in 1..MAX_DIMENSION && height in 1..MAX_DIMENSION

        fun readImageBytes(input: InputStream): ByteArray? {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer, 0, minOf(buffer.size, MAX_BYTES + 1 - output.size()))
                if (count <= 0) break
                if (output.size() + count > MAX_BYTES) return null
                output.write(buffer, 0, count)
            }
            return if (output.size() == 0) null else output.toByteArray()
        }
    }
}
