package vn.paymentalert.app.service

import android.app.Notification
import android.os.BadParcelableException
import android.os.Build
import android.os.Process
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
        if (pkg == packageName || sbn.user != Process.myUserHandle()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sbn.opPkg != pkg) return

        val app = application as? PaymentAlertApplication ?: return
        val account = app.session.currentAccount ?: return
        val connectedAt = connectedAtUtcMs
        val speechGeneration = app.speechQueue.generation()
        serviceScope.launch {
            val prefs = app.preferencesRepository.preferencesFlow.first()
            // Fail closed BEFORE extracting or inspecting notification extras.
            if (app.session.currentAccount != account || !_isConnected.value || !app.hasNotificationConsent(prefs) ||
                app.announcementsPaused(prefs, account.uid) ||
                !NotificationAccessHelper.isNotificationAccessGranted(this@PaymentNotificationListenerService)) return@launch

            val certSha256 = NotificationAccessHelper.getSigningCertSha256(this@PaymentNotificationListenerService, pkg)
            val bank = app.bankRegistry.findVerifiedBank(pkg, certSha256) ?: return@launch
            val sourceAllowed = {
                app.canProcessBank(account, bank.bankId) &&
                    app.bankRegistry.findVerifiedBank(
                        pkg, NotificationAccessHelper.getSigningCertSha256(app, pkg),
                    )?.bankId == bank.bankId
            }
            val isSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0

            val payload = NotificationPayload(
                packageName = pkg,
                signingCertSha256 = certSha256,
                notificationKey = sbn.key ?: return@launch,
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
                accountUid = account.uid,
                entitlement = entitlement,
                entitlementNowUtcMs = entitlementNow,
                enabledBankIds = prefs.enabledBankIds,
                announcementsPaused = app.announcementsPaused(prefs, account.uid),
                listenerConnectedAtUtcMs = connectedAt,
                announcementTemplate = prefs.announcementTemplate,
                stillAuthorized = {
                    connectedAtUtcMs == connectedAt && app.speechQueue.generation() == speechGeneration && sourceAllowed()
                },
            )

            val result = app.pipeline.process(payload, context) { readNotificationText(notification) }
            if (result !is PipelineResult.Accepted) return@launch
            if (!context.stillAuthorized()) {
                app.updateAnnouncementSkipped(result.transaction.id)
                return@launch
            }
            result.announcementText?.let { text ->
                app.speechQueue.enqueue(
                    SpeechItem(
                        id = result.transaction.id,
                        text = text,
                        isTest = false,
                        stillCurrent = {
                            sourceAllowed() && SpeechTemplateValidator.validated(context.announcementTemplate) != null
                        },
                    ), speechGeneration,
                )
                app.applicationScope.launch { app.speechQueue.drain(app.ttsEngine) }
            }
            if (context.stillAuthorized()) app.notifyTransactionResult(result, account)
        }
    }

    private fun readNotificationText(notification: Notification): NotificationText? = try {
        val extras = notification.extras
        NotificationText(
            title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
            text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
            bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
        )
    } catch (_: BadParcelableException) {
        null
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
