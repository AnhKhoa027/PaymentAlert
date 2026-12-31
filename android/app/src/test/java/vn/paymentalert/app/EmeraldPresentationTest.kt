package vn.paymentalert.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.data.local.AppPreferences
import vn.paymentalert.app.service.TtsReadiness
import vn.paymentalert.app.service.TtsStatus
import vn.paymentalert.app.ui.DeviceDiagnosticFacts
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.screens.bankLogoResource
import vn.paymentalert.app.ui.screens.forMerchantSession
import vn.paymentalert.app.ui.screens.formatShiftDuration
import vn.paymentalert.engine.model.AnnouncementStatus
import vn.paymentalert.engine.model.RecordedTransaction
import vn.paymentalert.app.ui.screens.listeningReady
import vn.paymentalert.app.ui.screens.listeningActive
import vn.paymentalert.app.ui.screens.transferMotionActive
import vn.paymentalert.engine.model.ParserStatus
import vn.paymentalert.engine.parser.BankRegistry

class EmeraldPresentationTest {
    @Test
    fun logosAreMappedToRegistryIdsEvenWhenTheParserIsDisabled() {
        val banks = BankRegistry.defaultBanks()
        assertEquals(R.drawable.pa_bank_vcb, bankLogoResource("vietcombank"))
        assertEquals(R.drawable.pa_bank_mb, bankLogoResource("mbbank"))
        assertEquals(R.drawable.pa_bank_tcb, bankLogoResource("techcombank"))
        assertEquals(R.drawable.pa_bank_bidv, bankLogoResource("bidv"))
        assertEquals(R.drawable.pa_bank_acb, bankLogoResource("acb"))
        assertEquals(ParserStatus.DISABLED, banks.single { it.bankId == "acb" }.status)
        assertEquals(5, banks.count { bankLogoResource(it.bankId) != null })
        assertNull(bankLogoResource("vietinbank"))
        assertNull(bankLogoResource("VCB"))
        assertNull(bankLogoResource("unknown"))
    }

    @Test
    fun readyPresentationRequiresEveryListeningPrerequisite() {
        val bank = BankRegistry.defaultBanks().first()
        val ready = MainUiState(
            notificationConsentGranted = true,
            notificationAccessGranted = true,
            listenerConnected = true,
            entitlementActive = true,
            ttsStatus = TtsStatus(TtsReadiness.READY),
            banks = listOf(bank.copy(status = ParserStatus.VERIFIED)),
            prefs = AppPreferences(enabledBankIds = setOf(bank.bankId)),
            deviceDiagnostics = DeviceDiagnosticFacts(installedVerifiedBankIds = setOf(bank.bankId)),
        )
        assertTrue(ready.listeningActive)
        assertTrue(ready.copy(ttsStatus = vn.paymentalert.app.service.TtsStatus()).transferMotionActive)
        assertFalse(ready.copy(prefs = ready.prefs.copy(announcementsPaused = true)).listeningActive)
        listOf(
            ready.copy(notificationConsentGranted = false),
            ready.copy(notificationAccessGranted = false),
            ready.copy(listenerConnected = false),
            ready.copy(entitlementActive = false),
            ready.copy(ttsStatus = TtsStatus()),
            ready.copy(deviceDiagnostics = DeviceDiagnosticFacts()),
            ready.copy(deviceDiagnostics = DeviceDiagnosticFacts(installedVerifiedBankIds = setOf("unrelated"))),
            ready.copy(banks = listOf(bank)),
            ready.copy(prefs = ready.prefs.copy(enabledBankIds = emptySet())),
        ).forEach { assertFalse(it.listeningReady) }
    }

    @Test
    fun shiftUsesItsOwnTransactionsAndElapsedMinutes() {
        val first = RecordedTransaction(
            "first", "vietcombank", 50_000L, 10_000L, 10_000L, sessionId = "ca-1",
            parserVersion = "test", announcementStatus = AnnouncementStatus.QUEUED,
        )
        val second = first.copy(id = "second", sessionId = "ca-2")
        val third = first.copy(id = "third", sessionId = null)
        assertEquals(listOf(first), listOf(first, second, third).forMerchantSession("ca-1"))
        assertEquals("3 giờ 12 phút", formatShiftDuration(10_000L, 10_000L + 192 * 60_000L))
        assertEquals("0 phút", formatShiftDuration(10_000L, 8_000L))
    }
}
