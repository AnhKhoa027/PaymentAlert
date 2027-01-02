package vn.paymentalert.app

import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.service.hasPlaybackFocus
import vn.paymentalert.app.service.isInstalledOfflineVietnameseVoice

class OfflineVoiceTest {
    @Test
    fun onlyGrantedFocusAllowsPlayback() {
        assertTrue(hasPlaybackFocus(AudioManager.AUDIOFOCUS_REQUEST_GRANTED))
        assertFalse(hasPlaybackFocus(AudioManager.AUDIOFOCUS_REQUEST_FAILED))
        assertFalse(hasPlaybackFocus(AudioManager.AUDIOFOCUS_REQUEST_DELAYED))
    }

    @Test
    fun requiresVietnameseVoiceInstalledForOfflineUse() {
        assertTrue(isInstalledOfflineVietnameseVoice("vi", requiresNetwork = false, isInstalled = true))
        assertFalse(isInstalledOfflineVietnameseVoice("vi", requiresNetwork = true, isInstalled = true))
        assertFalse(isInstalledOfflineVietnameseVoice("vi", requiresNetwork = false, isInstalled = false))
        assertFalse(isInstalledOfflineVietnameseVoice("en", requiresNetwork = false, isInstalled = true))
    }
}
