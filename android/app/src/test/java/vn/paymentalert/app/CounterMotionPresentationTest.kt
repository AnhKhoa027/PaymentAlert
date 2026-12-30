package vn.paymentalert.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.ui.screens.CounterMotionSpec
import vn.paymentalert.app.ui.screens.isTrustedGoogleAvatarUrl
import vn.paymentalert.app.ui.screens.userInitials

class CounterMotionPresentationTest {
    @Test
    fun initialsFallbackHandlesEmptySingleAndMultiWordNames() {
        assertEquals("PA", userInitials(null))
        assertEquals("PA", userInitials("   "))
        assertEquals("AN", userInitials("An"))
        assertEquals("MA", userInitials("Minh Anh"))
        assertEquals("NĐ", userInitials("Nguyễn Văn Đức"))
    }

    @Test
    fun avatarUrlAllowsOnlyHttpsGoogleUserContentHosts() {
        assertTrue(isTrustedGoogleAvatarUrl("https://lh3.googleusercontent.com/a/example"))
        assertFalse(isTrustedGoogleAvatarUrl("http://lh3.googleusercontent.com/a/example"))
        assertFalse(isTrustedGoogleAvatarUrl("https://evil.example/lh3.googleusercontent.com"))
        assertFalse(isTrustedGoogleAvatarUrl("https://example.com/avatar.png"))
        assertFalse(isTrustedGoogleAvatarUrl(""))
        assertFalse(isTrustedGoogleAvatarUrl(null))
    }

    @Test
    fun motionTimingsMatchCounterMotionFinalSpec() {
        assertEquals(820, CounterMotionSpec.LOGO_ARRIVAL_MS)
        assertEquals(380, CounterMotionSpec.SLIDE_ARRIVAL_MS)
        assertEquals(65L, CounterMotionSpec.HERO_DELAY_MS)
        assertEquals(115L, CounterMotionSpec.QUICK_DELAY_MS)
        assertEquals(160L, CounterMotionSpec.LEDGER_DELAY_MS)
        assertEquals(770, CounterMotionSpec.LOGO_CHIME_MS)
        assertEquals(720, CounterMotionSpec.LOGO_HALO_MS)
        assertEquals(1200, CounterMotionSpec.ROW_NOTICE_MS)
        assertEquals(130, CounterMotionSpec.PRESS_MS)
    }
}
