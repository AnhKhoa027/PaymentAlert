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
import vn.paymentalert.engine.model.NotificationPayload
import vn.paymentalert.engine.model.PipelineResult
import vn.paymentalert.engine.pipeline.PipelineContext
import vn.paymentalert.engine.pipeline.NotificationText
import vn.paymentalert.engine.speech.SpeechItem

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
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val app = application as? PaymentAlertApplication ?: return
        serviceScope.launch {
            val prefs = app.preferencesRepository.preferencesFlow.first()
            // Fail closed BEFORE extracting or inspecting notification extras.
            if (!_isConnected.value || !prefs.notificationConsentGranted ||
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

            val context = PipelineContext(
                consentGranted = prefs.notificationConsentGranted,
                entitlement = prefs.entitlementFor(app.session.currentUid),
                enabledBankIds = prefs.enabledBankIds,
                activeSessionId = prefs.activeSessionId,
                announcementsPaused = prefs.announcementsPaused,
                listenerConnectedAtUtcMs = connectedAtUtcMs,
                announcementTemplate = prefs.announcementTemplate,
                allowExperimentalPackageOverride = false,
            )

            val result = app.pipeline.process(payload, context) {
                val extras = notification.extras
                NotificationText(
                    title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                    text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
                    bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
                )
            }
            when (result) {
                is PipelineResult.Accepted -> {
                    val textToSpeak = result.announcementText
                    if (!textToSpeak.isNullOrBlank()) {
                        app.speechQueue.enqueue(
                            SpeechItem(
                                id = result.transaction.id,
                                text = textToSpeak,
                                isTest = false,
                            ),
                        )
                        app.speechQueue.drain(app.ttsEngine)
                    }
                }
                is PipelineResult.Duplicate, is PipelineResult.Ignored -> Unit
            }
        }
    }

    override fun onDestroy() {
        _isConnected.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
