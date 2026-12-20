package vn.paymentalert.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.service.isInstalledOfflineVietnameseVoice

class OfflineVoiceTest {
    @Test
    fun requiresVietnameseVoiceInstalledForOfflineUse() {
        assertTrue(isInstalledOfflineVietnameseVoice("vi", requiresNetwork = false, isInstalled = true))
        assertFalse(isInstalledOfflineVietnameseVoice("vi", requiresNetwork = true, isInstalled = true))
        assertFalse(isInstalledOfflineVietnameseVoice("vi", requiresNetwork = false, isInstalled = false))
        assertFalse(isInstalledOfflineVietnameseVoice("en", requiresNetwork = false, isInstalled = true))
    }
}
