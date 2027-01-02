package vn.paymentalert.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.service.TtsReadiness
import vn.paymentalert.app.service.vietnameseReadiness
import vn.paymentalert.app.data.remote.ApiResult
import vn.paymentalert.app.ui.DiagnosticStatus
import vn.paymentalert.app.ui.backendReading
import vn.paymentalert.app.ui.bankAppInstalled
import vn.paymentalert.app.ui.bankSupportReading
import vn.paymentalert.app.ui.listenerStatus

class DiagnosticStatusTest {
    @Test fun listenerRequiresActualPermissionEvenWithStaleConnection() {
        assertEquals(DiagnosticStatus.BLOCKED, listenerStatus(false, true))
        assertEquals(DiagnosticStatus.BLOCKED, listenerStatus(false, false))
    }

    @Test fun grantedListenerShowsConnectionState() {
        assertEquals(DiagnosticStatus.WARNING, listenerStatus(true, false))
        assertEquals(DiagnosticStatus.READY, listenerStatus(true, true))
    }

    @Test fun vietnameseVoiceDistinguishesMissingDataAndNetworkOnly() {
        assertEquals(TtsReadiness.VOICE_DATA_MISSING, vietnameseReadiness(false, -1))
        assertEquals(TtsReadiness.LANGUAGE_UNSUPPORTED, vietnameseReadiness(false, -2))
        assertEquals(TtsReadiness.OFFLINE_VOICE_UNAVAILABLE, vietnameseReadiness(false, 0))
        assertEquals(TtsReadiness.READY, vietnameseReadiness(true, 0))
    }

    @Test fun backendCheckDistinguishesSuccessfulResponseAndDeniedSession() {
        assertEquals(DiagnosticStatus.READY, backendReading(ApiResult.Success(Unit)).status)
        assertEquals(DiagnosticStatus.WARNING, backendReading(ApiResult.Error("UNAUTHENTICATED", "", 401)).status)
        assertEquals(DiagnosticStatus.ERROR, backendReading(ApiResult.Error("INTERNAL", "", 500)).status)
    }

    @Test fun attentionListExcludesOptionalUnknownAndPendingChecks() {
        assertTrue(DiagnosticStatus.WARNING.needsAttention)
        assertTrue(DiagnosticStatus.ERROR.needsAttention)
        listOf(DiagnosticStatus.READY, DiagnosticStatus.CHECKING, DiagnosticStatus.NOT_CONFIGURED,
            DiagnosticStatus.NOT_APPLICABLE, DiagnosticStatus.UNKNOWN).forEach {
            assertFalse(it.needsAttention)
        }
    }

    @Test fun bankAppMustMatchAnEnabledVerifiedBank() {
        assertNull(bankAppInstalled(emptySet(), setOf("inactive")))
        assertNull(bankAppInstalled(setOf("active"), null))
        assertEquals(false, bankAppInstalled(setOf("active"), setOf("inactive")))
        assertEquals(true, bankAppInstalled(setOf("active"), setOf("active", "inactive")))
    }

    @Test fun bankSupportDistinguishesUnverifiedAndDisabledSources() {
        assertEquals(DiagnosticStatus.NOT_VERIFIED, bankSupportReading(false, false).status)
        assertEquals(DiagnosticStatus.NOT_CONFIGURED, bankSupportReading(true, false).status)
        assertEquals(DiagnosticStatus.READY, bankSupportReading(true, true).status)
    }
}
