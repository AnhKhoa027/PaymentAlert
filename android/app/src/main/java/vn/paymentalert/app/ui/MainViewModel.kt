package vn.paymentalert.app.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import vn.paymentalert.app.BuildConfig
import vn.paymentalert.app.PaymentAlertApplication
import vn.paymentalert.app.data.local.AppPreferences
import vn.paymentalert.app.data.local.LocalQrImage
import vn.paymentalert.app.data.local.MerchantSessionEntity
import vn.paymentalert.app.data.remote.AccountDeletionStatus
import vn.paymentalert.app.data.remote.ApiResult
import vn.paymentalert.app.data.remote.NoGoogleCredentialException
import vn.paymentalert.app.data.remote.SupportTopic
import vn.paymentalert.app.service.NotificationAccessHelper
import vn.paymentalert.app.service.PaymentNotificationListenerService
import vn.paymentalert.app.service.SubscriptionProductUi
import vn.paymentalert.app.service.TtsStatus
import vn.paymentalert.engine.analytics.DashboardStatistics
import vn.paymentalert.engine.analytics.StatisticsCalculator
import vn.paymentalert.engine.entitlement.EntitlementStateMachine
import vn.paymentalert.engine.export.CsvExporter
import vn.paymentalert.engine.matching.OrderAmountMatcher
import vn.paymentalert.engine.model.BankDefinition
import vn.paymentalert.engine.model.MerchantSessionStatus
import vn.paymentalert.engine.model.OrderMatchResult
import vn.paymentalert.engine.model.RecordedTransaction
import vn.paymentalert.engine.speech.AnnouncementFormatter
import vn.paymentalert.engine.speech.SpeechItem
import java.util.UUID
import java.security.MessageDigest

data class MainUiState(
    val prefs: AppPreferences = AppPreferences(),
    val transactions: List<RecordedTransaction> = emptyList(),
    val stats: DashboardStatistics = StatisticsCalculator.calculate(emptyList(), System.currentTimeMillis()),
    val latestSession: MerchantSessionEntity? = null,
    val banks: List<BankDefinition> = emptyList(),
    val notificationAccessGranted: Boolean = false,
    val listenerConnected: Boolean = false,
    val ttsStatus: TtsStatus = TtsStatus(),
    val billingProducts: List<SubscriptionProductUi> = emptyList(),
    val billingMessage: String? = null,
    val entitlementActive: Boolean = false,
    val entitlementStatusLabel: String = "",
    val mediaVolumePercent: Int = 0,
)

internal data class QrImageState(
    val bitmap: Bitmap? = null,
    val busy: Boolean = false,
    val error: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PaymentAlertApplication
    private val _toastMessage = MutableStateFlow<String?>(null)
    val signedIn = app.session.uid.map { it != null }
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()
    private val _deletionInProgress = MutableStateFlow(false)
    val deletionInProgress = _deletionInProgress.asStateFlow()
    private val _supportInProgress = MutableStateFlow(false)
    val supportInProgress = _supportInProgress.asStateFlow()
    private val localQrImage = LocalQrImage(app)
    private val qrImageLock = Mutex()
    private val _qrImage = MutableStateFlow(QrImageState())
    internal val qrImage = _qrImage.asStateFlow()

    private val _accessGranted = MutableStateFlow(NotificationAccessHelper.isNotificationAccessGranted(app))
    private val _volumePercent = MutableStateFlow(app.ttsEngine.getMediaVolumePercent())

    private val baseFlow = combine(
        combine(app.preferencesRepository.preferencesFlow, app.session.account, app.entitlementChanges) { prefs, account, _ ->
            prefs.copy(entitlement = prefs.entitlementFor(account?.uid))
        },
        app.repository.transactionsFlow,
        app.repository.latestSessionFlow,
        PaymentNotificationListenerService.isConnected,
        app.ttsEngine.status,
    ) { prefs, txs, session, connected, tts ->
        val now = System.currentTimeMillis()
        val verifiedNow = app.verifiedNow(prefs.entitlement)
        val effective = verifiedNow?.let { EntitlementStateMachine.effectiveState(prefs.entitlement, it) }
            ?: vn.paymentalert.engine.model.EntitlementState.ENTITLEMENT_UNKNOWN
        MainUiState(
            prefs = prefs,
            transactions = txs,
            stats = StatisticsCalculator.calculate(txs, now),
            latestSession = session,
            banks = app.bankRegistry.allBanks(),
            listenerConnected = connected,
            ttsStatus = tts,
            entitlementActive = verifiedNow?.let { EntitlementStateMachine.canProcessNotifications(prefs.entitlement, it) } == true,
            entitlementStatusLabel = EntitlementStateMachine.statusLabelVi(effective),
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        baseFlow,
        _accessGranted,
        _volumePercent,
        app.billingManager.products,
        app.billingManager.statusMessage,
    ) { state, access, volume, products, billingMsg ->
        state.copy(
            notificationAccessGranted = access,
            mediaVolumePercent = volume,
            billingProducts = products,
            billingMessage = billingMsg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(banks = app.bankRegistry.allBanks()),
    )

    fun refreshDiagnostics() {
        _accessGranted.value = NotificationAccessHelper.isNotificationAccessGranted(app)
        _volumePercent.value = app.ttsEngine.getMediaVolumePercent()
    }

    fun clearMessage() {
        _toastMessage.value = null
    }

    fun completeOnboarding(consentGranted: Boolean) {
        viewModelScope.launch {
            app.setNotificationConsent(consentGranted, completeOnboarding = true)
            _toastMessage.value = if (consentGranted) {
                "Đã lưu đồng ý quyền riêng tư. Hãy cấp quyền truy cập thông báo khi sẵn sàng."
            } else {
                "Bạn đã từ chối quyền nghe thông báo. Có thể bật lại trong Cài đặt."
            }
        }
    }

    fun setNotificationConsent(granted: Boolean) {
        viewModelScope.launch {
            app.setNotificationConsent(granted)
        }
    }

    fun toggleBank(bankId: String, enabled: Boolean) {
        viewModelScope.launch {
            app.preferencesRepository.toggleBank(bankId, enabled)
        }
    }

    fun openNotificationAccessSettings() {
        NotificationAccessHelper.openNotificationAccessSettings(app)
    }

    fun startMerchantSession() {
        viewModelScope.launch {
            val sessionId = app.repository.startMerchantSession()
            app.preferencesRepository.setActiveSessionId(sessionId)
            app.setAnnouncementsPaused(false)
            _toastMessage.value = "Đã bắt đầu phiên bán hàng."
        }
    }

    fun togglePauseAnnouncements(paused: Boolean) {
        viewModelScope.launch {
            app.setAnnouncementsPaused(paused)
            uiState.value.latestSession?.let { sess ->
                if (sess.status != MerchantSessionStatus.ENDED.name) {
                    app.repository.updateMerchantSessionStatus(
                        sess,
                        if (paused) MerchantSessionStatus.PAUSED else MerchantSessionStatus.ACTIVE,
                    )
                }
            }
            _toastMessage.value = if (paused) "Đã tạm dừng đọc thông báo." else "Đã tiếp tục đọc thông báo."
        }
    }

    fun endMerchantSession() {
        viewModelScope.launch {
            uiState.value.latestSession?.let { sess ->
                app.repository.updateMerchantSessionStatus(sess, MerchantSessionStatus.ENDED)
            }
            app.preferencesRepository.setActiveSessionId(null)
            _toastMessage.value = "Đã kết thúc phiên bán hàng."
        }
    }

    /**
     * Safe Test Mode (FR20):
     * Speaks a clearly labeled synthetic announcement starting with "Thông báo thử nghiệm."
     * NEVER inserts into Room transactions, statistics, or order matching.
     */
    fun triggerSafeTestAnnouncement(sampleAmountVnd: Long = 150_000L) {
        val ttsStatus = app.ttsEngine.status.value
        if (!ttsStatus.vietnameseAvailable) {
            _toastMessage.value = ttsStatus.lastError ?: "Giọng đọc đang khởi tạo. Vui lòng thử lại."
            return
        }
        val message = AnnouncementFormatter.formatSafeTest(sampleAmountVnd)
        val generation = app.speechQueue.generation()
        val account = app.session.currentAccount
        viewModelScope.launch {
            val enqueued = app.speechQueue.enqueue(
                SpeechItem(
                    id = "test_${UUID.randomUUID()}",
                    text = message,
                    isTest = true,
                    stillCurrent = { app.session.currentAccount == account },
                ), generation,
            )
            if (!enqueued) {
                _toastMessage.value = "Hàng đợi đọc đang đầy, vui lòng thử lại sau."
                return@launch
            }
            _toastMessage.value = "Đang đọc mẫu thử (không lưu vào lịch sử giao dịch)."
            app.applicationScope.launch { app.speechQueue.drain(app.ttsEngine) }
        }
    }

    fun updateSpeechSettings(rate: Float, pitch: Float, template: String) {
        viewModelScope.launch {
            app.preferencesRepository.updateSpeechSettings(rate, pitch, template)
            _toastMessage.value = "Đã lưu cài đặt giọng đọc."
        }
    }

    fun setPrivacyMode(enabled: Boolean) {
        viewModelScope.launch { app.preferencesRepository.setPrivacyMode(enabled) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { app.preferencesRepository.setDarkTheme(enabled) }
    }

    fun updateQrConfig(label: String, accountHint: String) {
        viewModelScope.launch {
            app.preferencesRepository.updateQrConfig(label, accountHint)
            _toastMessage.value = "Đã lưu thông tin QR cục bộ."
        }
    }

    fun loadQrImage() = updateQrImage("Không thể mở ảnh QR đã lưu.", localQrImage::load)

    fun selectQrImage(uri: Uri) = updateQrImage("Không thể đọc ảnh. Chọn ảnh tối đa 5 MB và 2.048 px mỗi chiều.") {
        requireNotNull(localQrImage.replace(uri))
    }

    fun removeQrImage() = updateQrImage("Không thể xóa ảnh QR. Vui lòng thử lại.") {
        localQrImage.remove()
        null
    }

    private fun updateQrImage(errorMessage: String, action: () -> Bitmap?) {
        viewModelScope.launch {
            qrImageLock.withLock {
                val previous = _qrImage.value
                _qrImage.value = previous.copy(busy = true, error = null)
                _qrImage.value = try {
                    QrImageState(bitmap = withContext(Dispatchers.IO) { action() })
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    previous.copy(error = errorMessage)
                }
            }
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            app.repository.deleteTransaction(id)
            _toastMessage.value = "Đã xóa bản ghi."
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            app.repository.clearAllHistory()
            _toastMessage.value = "Đã xóa toàn bộ lịch sử giao dịch trên thiết bị."
        }
    }

    fun shareCsvExport() {
        val csv = CsvExporter.export(uiState.value.transactions)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "PaymentAlert_LichSuGiaoDich.csv")
            putExtra(Intent.EXTRA_TEXT, csv)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        app.startActivity(Intent.createChooser(intent, "Xuất CSV lịch sử giao dịch").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun matchOrderAmount(expectedAmountVnd: Long, windowMinutes: Long = 30L): OrderMatchResult {
        val since = System.currentTimeMillis() - windowMinutes * 60_000L
        return OrderAmountMatcher.match(expectedAmountVnd, uiState.value.transactions, since)
    }

    fun refreshBillingProducts() {
        app.billingManager.connectAndQueryProducts()
    }

    fun purchaseSubscription(activity: Activity, productId: String) {
        val uid = app.session.currentUid ?: return
        val accountId = MessageDigest.getInstance("SHA-256")
            .digest(uid.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        app.billingManager.launchSubscriptionPurchase(activity, productId, accountId)
    }

    fun restorePurchases() {
        app.billingManager.restorePurchases()
    }

    fun signIn(activity: Activity) {
        viewModelScope.launch {
            try {
                app.session.signIn(activity, app::invalidateAccountEntitlement)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: NoGoogleCredentialException) {
                _toastMessage.value = "Không tìm thấy tài khoản Google trên thiết bị."
            } catch (_: Exception) {
                _toastMessage.value = "Không thể đăng nhập Google. Kiểm tra cấu hình và thử lại."
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            try {
                app.signOut()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _toastMessage.value = "Không thể xóa phiên chọn tài khoản Google trên thiết bị."
            }
        }
    }

    fun requestAccountDeletion(activity: Activity) {
        val account = app.session.currentAccount ?: return
        val uid = account.uid
        if (!_deletionInProgress.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                app.session.reauthenticate(activity, uid)
                val token = app.session.idTokenFor(uid, forceRefresh = true)
                if (app.session.currentAccount != account) return@launch
                val result = app.entitlementApiClient.requestAccountDeletion(token)
                if (result is ApiResult.Success) app.invalidateAccountEntitlement(account)
                if (app.session.currentAccount == account) {
                    _toastMessage.value = when (result) {
                        is ApiResult.Error -> result.messageVi
                        is ApiResult.Success -> when (result.data) {
                            AccountDeletionStatus.PENDING -> "Đã tiếp nhận yêu cầu xóa tài khoản. Đang chờ xử lý."
                            AccountDeletionStatus.PROCESSING -> "Yêu cầu xóa tài khoản đang được xử lý."
                            AccountDeletionStatus.COMPLETED -> "Máy chủ xác nhận đã xóa tài khoản."
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _toastMessage.value = "Không thể xác thực lại tài khoản. Vui lòng thử lại."
            } finally {
                _deletionInProgress.value = false
            }
        }
    }

    fun submitSupport(topic: SupportTopic) {
        val uid = app.session.currentUid ?: return
        if (!_supportInProgress.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                val token = app.session.idTokenFor(uid)
                val result = app.entitlementApiClient.submitSupport(token, topic, BuildConfig.VERSION_NAME)
                if (app.session.currentUid == uid) {
                    _toastMessage.value = when (result) {
                        is ApiResult.Error -> result.messageVi
                        is ApiResult.Success -> "Đã gửi yêu cầu hỗ trợ. Mã yêu cầu: ${result.data}"
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (app.session.currentUid == uid) {
                    _toastMessage.value = "Không thể xác thực để gửi yêu cầu. Vui lòng thử lại."
                }
            } finally {
                _supportInProgress.value = false
            }
        }
    }

    fun activateTrialOnServer() {
        viewModelScope.launch {
            when (val res = app.requestAccountEntitlement(app.entitlementApiClient::activateTrial)) {
                is ApiResult.Success -> {
                    _toastMessage.value = EntitlementStateMachine.statusLabelVi(
                        app.verifiedNow(res.data)?.let { EntitlementStateMachine.effectiveState(res.data, it) }
                            ?: vn.paymentalert.engine.model.EntitlementState.ENTITLEMENT_UNKNOWN,
                    )
                }
                is ApiResult.Error -> _toastMessage.value = res.messageVi
            }
        }
    }

    fun syncEntitlementFromServer() {
        viewModelScope.launch {
            when (val res = app.requestAccountEntitlement()) {
                is ApiResult.Success -> {
                    _toastMessage.value = "Đã đồng bộ trạng thái thuê bao."
                }
                is ApiResult.Error -> _toastMessage.value = res.messageVi
            }
        }
    }
}
