package vn.paymentalert.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.data.local.LocalQrImage

class LocalQrImageTest {
    @Test
    fun rejectsImagesThatExceedTheByteLimit() {
        val smallImage = byteArrayOf(1, 2, 3)
        assertArrayEquals(smallImage, LocalQrImage.readImageBytes(smallImage.inputStream()))
        val maxSizeImage = ByteArray(LocalQrImage.MAX_BYTES) { 42 }
        assertArrayEquals(maxSizeImage, LocalQrImage.readImageBytes(maxSizeImage.inputStream()))
        assertNull(LocalQrImage.readImageBytes(ByteArray(LocalQrImage.MAX_BYTES + 1).inputStream()))
        assertNull(LocalQrImage.readImageBytes(byteArrayOf().inputStream()))
    }

    @Test
    fun acceptsOnlyPositiveBoundedDimensions() {
        assertTrue(LocalQrImage.hasSupportedDimensions(1024, 1024))
        assertTrue(LocalQrImage.hasSupportedDimensions(2048, 2048))
        assertFalse(LocalQrImage.hasSupportedDimensions(2049, 1))
        assertFalse(LocalQrImage.hasSupportedDimensions(0, 1024))
        assertFalse(LocalQrImage.hasSupportedDimensions(1024, -1))
        assertFalse(LocalQrImage.hasSupportedDimensions(Int.MAX_VALUE, Int.MAX_VALUE))
    }
}
