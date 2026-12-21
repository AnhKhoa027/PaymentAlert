package vn.paymentalert.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.ui.EntryScreen
import vn.paymentalert.app.data.local.SetupStep
import vn.paymentalert.app.data.local.AppPreferences
import vn.paymentalert.app.ui.entryScreen

class EntryScreenTest {
    @Test fun waitsForPreferencesBeforeShowingWelcome() {
        assertEquals(EntryScreen.LOADING, entryScreen(false, false, false, false))
    }

    @Test fun freshSignedOutUserSeesGoogleSignIn() {
        assertEquals(EntryScreen.WELCOME, entryScreen(true, false, false, false))
    }

    @Test fun restoredSessionResumesAtConsent() {
        assertEquals(EntryScreen.CONSENT, entryScreen(true, false, true, false))
        assertEquals(EntryScreen.CONSENT, entryScreen(true, false, true, true))
        assertEquals(EntryScreen.CONSENT, entryScreen(true, true, true, true, hasAccountSetup = true))
    }

    @Test fun returningAndPreviewUsersCanAccessLocalFeatures() {
        assertEquals(EntryScreen.HOME, entryScreen(true, true, false, false))
        assertEquals(EntryScreen.HOME, entryScreen(true, false, false, true))
    }

    @Test fun accountResumesSavedSetupStepAndCompletedAccountSkipsSetup() {
        assertEquals(EntryScreen.SETUP, entryScreen(true, true, true, false, SetupStep.VOICE))
        assertEquals(EntryScreen.HOME, entryScreen(true, true, true, false, SetupStep.COMPLETE))
    }

    @Test fun notificationConsentBelongsToTheAccountThatGrantedIt() {
        val prefs = AppPreferences(notificationConsentUids = setOf("account-a"), onboardingCompleted = true)
        assertTrue(prefs.notificationConsentFor("account-a"))
        assertFalse(prefs.notificationConsentFor("account-b"))
        assertFalse(prefs.notificationConsentFor(null))
        assertFalse(prefs.copy(notificationConsentUids = emptySet()).notificationConsentFor("account-a"))
    }
}
