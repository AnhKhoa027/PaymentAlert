package vn.paymentalert.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import vn.paymentalert.app.PaymentAlertApplication
import vn.paymentalert.engine.entitlement.EntitlementStateMachine
import vn.paymentalert.engine.model.NotificationPayload
import vn.paymentalert.engine.model.PipelineResult
import vn.paymentalert.engine.pipeline.PipelineContext
import vn.paymentalert.engine.pipeline.NotificationText
import vn.paymentalert.engine.speech.SpeechItem
import vn.paymentalert.engine.speech.SpeechTemplateValidator

/**
 * Local-first NotificationListenerService.
 * - Tracks connection state and reconnect cutoff so old notifications are never reprocessed.
 * - Checks consent, entitlement, bank identity + SHA-256 signing certificate BEFORE reading text.
 * - Never logs, persists, or transmits raw notification contents.
 */
class PaymentNotificationListenerService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var connectedAtUtcMs: Long = Long.MAX_VALUE

    override fun onListenerConnected() {
        super.onListenerConnected()
        connectedAtUtcMs = System.currentTimeMillis()
        _isConnected.value = true
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        connectedAtUtcMs = Long.MAX_VALUE
        _isConnected.value = false
        (application as? PaymentAlertApplication)?.speechQueue?.cancel()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val app = application as? PaymentAlertApplication ?: return
        val account = app.session.currentAccount ?: return
        val speechGeneration = app.speechQueue.generation()
        serviceScope.launch {
            val prefs = app.preferencesRepository.preferencesFlow.first()
            // Fail closed BEFORE extracting or inspecting notification extras.
            if (app.session.currentAccount != account || !_isConnected.value || !app.hasNotificationConsent(prefs) ||
                !NotificationAccessHelper.isNotificationAccessGranted(this@PaymentNotificationListenerService)) return@launch

            val certSha256 = NotificationAccessHelper.getSigningCertSha256(this@PaymentNotificationListenerService, pkg)
            val isSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0

            val payload = NotificationPayload(
                packageName = pkg,
                signingCertSha256 = certSha256,
                notificationKey = sbn.key ?: "$pkg:${sbn.id}:${sbn.postTime}",
                title = "",
                text = "",
                bigText = null,
                postTimeMs = sbn.postTime,
                isGroupSummary = isSummary,
            )

            val entitlement = prefs.entitlementFor(account.uid)
            val entitlementNow = app.verifiedNow(entitlement) ?: return@launch
            val context = PipelineContext(
                consentGranted = app.hasNotificationConsent(prefs),
                entitlement = entitlement,
                entitlementNowUtcMs = entitlementNow,
                enabledBankIds = prefs.enabledBankIds,
                activeSessionId = prefs.activeSessionId,
                announcementsPaused = prefs.announcementsPaused,
                listenerConnectedAtUtcMs = connectedAtUtcMs,
                announcementTemplate = prefs.announcementTemplate,
                allowExperimentalPackageOverride = false,
                stillAuthorized = {
                    app.session.currentAccount == account && _isConnected.value &&
                        app.hasNotificationConsent(prefs) &&
                        NotificationAccessHelper.isNotificationAccessGranted(this@PaymentNotificationListenerService) &&
                        app.verifiedNow(entitlement)?.let {
                            EntitlementStateMachine.canProcessNotifications(entitlement, it)
                        } == true
                },
            )

            val result = app.pipeline.process(payload, context) {
                val extras = notification.extras
                NotificationText(
                    title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                    text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
                    bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
                )
            }
            if (app.session.currentAccount == account) {
                app.notifyTransactionResult(result, account.uid)
            }
            when (result) {
                is PipelineResult.Accepted -> {
                    val textToSpeak = result.announcementText
                    if (!textToSpeak.isNullOrBlank() && app.session.currentAccount == account) {
                        app.speechQueue.enqueue(
                            SpeechItem(
                                id = result.transaction.id,
                                text = textToSpeak,
                                isTest = false,
                                stillCurrent = {
                                    app.session.currentAccount == account &&
                                        SpeechTemplateValidator.validated(context.announcementTemplate) != null
                                },
                            ), speechGeneration,
                        )
                        app.applicationScope.launch { app.speechQueue.drain(app.ttsEngine) }
                    }
                }
                is PipelineResult.Duplicate, is PipelineResult.Ignored -> Unit
            }
        }
    }

    override fun onDestroy() {
        _isConnected.value = false
        (application as? PaymentAlertApplication)?.speechQueue?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
