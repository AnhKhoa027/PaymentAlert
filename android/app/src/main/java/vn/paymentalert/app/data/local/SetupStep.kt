package vn.paymentalert.app.data.local

enum class SetupStep {
    TRIAL, NOTIFICATIONS, BANKS, VOICE, DIAGNOSTICS, COMPLETE;

    fun next(): SetupStep = entries.getOrElse(ordinal + 1) { COMPLETE }
}
