package vn.paymentalert.app.ui

import vn.paymentalert.app.data.local.SetupStep

internal enum class EntryScreen { LOADING, WELCOME, CONSENT, SETUP, HOME }

internal fun entryScreen(
    preferencesLoaded: Boolean,
    onboardingCompleted: Boolean,
    signedIn: Boolean,
    preview: Boolean,
    setupStep: SetupStep? = null,
    hasAccountSetup: Boolean = false,
): EntryScreen = when {
    !preferencesLoaded -> EntryScreen.LOADING
    !signedIn -> if (onboardingCompleted || preview) EntryScreen.HOME else EntryScreen.WELCOME
    setupStep == SetupStep.COMPLETE -> EntryScreen.HOME
    setupStep != null -> EntryScreen.SETUP
    hasAccountSetup || !onboardingCompleted -> EntryScreen.CONSENT
    else -> EntryScreen.HOME
}
