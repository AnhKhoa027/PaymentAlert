package vn.paymentalert.app.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.app.ActivityManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import androidx.core.net.toUri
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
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
import vn.paymentalert.app.data.remote.AccountIdentity
import vn.paymentalert.app.data.remote.ApiResult
import vn.paymentalert.app.data.remote.googleSignInError
import vn.paymentalert.app.data.local.SetupStep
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
import vn.paymentalert.engine.model.ParserStatus
import vn.paymentalert.engine.speech.AnnouncementFormatter
import vn.paymentalert.engine.speech.SpeechItem
import vn.paymentalert.engine.speech.SpeechTemplateValidator
import vn.paymentalert.engine.speech.SpeechVoiceSettings
import vn.paymentalert.engine.model.EntitlementState
import java.util.UUID
import java.security.MessageDigest

data class MainUiState(
    val preferencesLoaded: Boolean = false,
    val onboardingAccount: Boolean = false,
    val notificationConsentGranted: Boolean = false,
    val accountName: String? = null,
    val accountEmail: String? = null,
    val accountPhotoUrl: String? = null,
    val accountUid: String? = null,
    val accountGeneration: Long? = null,
    val setupStep: SetupStep? = null,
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
    val entitlementState: EntitlementState = EntitlementState.ENTITLEMENT_UNKNOWN,
    val entitlementDaysRemaining: Long? = null,
    val mediaVolumePercent: Int = 0,
    val deviceDiagnostics: DeviceDiagnosticFacts = DeviceDiagnosticFacts(),
    val backendReading: DiagnosticReading? = null,
)

internal val MainUiState.enabledVerifiedBankIds: Set<String>
    get() = banks.filter { it.status == ParserStatus.VERIFIED && it.bankId in prefs.enabledBankIds }
        .mapTo(mutableSetOf()) { it.bankId }

internal data class QrImageState(
    val bitmap: Bitmap? = null,
    val busy: Boolean = false,
    val error: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PaymentAlertApplication
    private val _toastMessage = MutableStateFlow<String?>(null)
    val signedIn = app.session.uid.map { it != null }.stateIn(
        viewModelScope, SharingStarted.Eagerly, app.session.currentUid != null,
    )
    private val _signInBusy = MutableStateFlow(false)
    val signInBusy = _signInBusy.asStateFlow()
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()
    private val _deletionInProgress = MutableStateFlow(false)
    val deletionInProgress = _deletionInProgress.asStateFlow()
    private val _supportInProgress = MutableStateFlow(false)
    val supportInProgress = _supportInProgress.asStateFlow()
    internal val acceptedEvents = app.acceptedEvents
    internal fun currentSessionGeneration(uid: String): Long? =
        app.session.currentAccount?.takeIf { it.uid == uid }?.generation
    private val localQrImage = LocalQrImage(app)
    private val qrImageLock = Mutex()
    private val _qrImage = MutableStateFlow(QrImageState())
    internal val qrImage = _qrImage.asStateFlow()

    private val _accessGranted = MutableStateFlow(NotificationAccessHelper.isNotificationAccessGranted(app))
    private val _volumePercent = MutableStateFlow(app.ttsEngine.getMediaVolumePercent())
    private val _deviceDiagnostics = MutableStateFlow(DeviceDiagnosticFacts())
    private var returningFromTtsSettings = false

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val accountHistory = app.session.account.flatMapLatest { account ->
        if (account == null) {
            flowOf(Triple(null, emptyList(), null))
        } else {
            combine(app.repository.transactionsFlow(account.uid), app.repository.latestSessionFlow(account.uid)) { txs, shift ->
                Triple(account, txs, shift)
            }
        }
    }

    private val baseFlow = combine(
        combine(app.preferencesRepository.preferencesFlow, app.session.account, app.entitlementChanges) { prefs, account, _ ->
            prefs.copy(
                entitlement = prefs.entitlementFor(account?.uid),
                announcementsPaused = prefs.announcementsPausedFor(account?.uid),
            ) to account
        },
        accountHistory,
        PaymentNotificationListenerService.isConnected,
        app.ttsEngine.status,
    ) { (prefs, account), (historyAccount, history, shift), connected, tts ->
        val uid = account?.uid
        val txs = history.takeIf { account == historyAccount }.orEmpty()
        val now = System.currentTimeMillis()
        val verifiedNow = app.verifiedNow(prefs.entitlement)
        val effective = verifiedNow?.let { EntitlementStateMachine.effectiveState(prefs.entitlement, it) }
            ?: EntitlementState.ENTITLEMENT_UNKNOWN
        val (accountName, accountEmail) = app.session.displayIdentity(uid)
        MainUiState(
            preferencesLoaded = true,
            onboardingAccount = uid != null,
            notificationConsentGranted = prefs.notificationConsentFor(uid),
            accountName = accountName,
            accountEmail = accountEmail,
            accountPhotoUrl = app.session.accountPhotoUrl(uid),
            accountUid = uid,
            accountGeneration = account?.generation,
            setupStep = uid?.let(prefs.setupByAccount::get),
            prefs = prefs,
            transactions = txs,
            stats = StatisticsCalculator.calculate(txs, now),
            latestSession = shift.takeIf { account == historyAccount },
            banks = app.bankRegistry.allBanks(),
            listenerConnected = connected,
            ttsStatus = tts,
            entitlementActive = verifiedNow?.let { EntitlementStateMachine.canProcessNotifications(prefs.entitlement, it) } == true,
            entitlementStatusLabel = EntitlementStateMachine.statusLabelVi(effective),
            entitlementState = effective,
            entitlementDaysRemaining = verifiedNow?.let { current ->
                prefs.entitlement.validUntilUtcMs?.takeIf { it > current }?.let { expires ->
                    (expires - current - 1) / 86_400_000 + 1
                }
            },
        )
    }

    private val runtimeFlow = combine(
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
    }

    val uiState: StateFlow<MainUiState> = combine(runtimeFlow, _deviceDiagnostics, app.session.account, app.accountSync) { state, facts, account, sync ->
        val reading = if (account != null && sync.account == account) {
            sync.result?.let(::backendReading) ?: DiagnosticReading(DiagnosticStatus.CHECKING, "Đang đồng bộ thông tin tài khoản.")
        } else null
        if (state.accountUid != account?.uid || state.accountGeneration != account?.generation) {
            MainUiState(banks = state.banks, deviceDiagnostics = facts, backendReading = reading)
        } else {
            state.copy(deviceDiagnostics = facts, backendReading = reading)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(banks = app.bankRegistry.allBanks()),
    )

    fun refreshDiagnostics() {
        if (returningFromTtsSettings) {
            returningFromTtsSettings = false
            viewModelScope.launch {
                app.speechQueue.cancel()
                app.ttsEngine.reloadAfterSettings()
            }
        }
        _accessGranted.value = NotificationAccessHelper.isNotificationAccessGranted(app)
        _volumePercent.value = app.ttsEngine.getMediaVolumePercent()
        val connectivity = app.getSystemService(ConnectivityManager::class.java)
        val audio = app.getSystemService(AudioManager::class.java)
        val am = app.getSystemService(ActivityManager::class.java)
        val verifiedBanks = app.bankRegistry.allBanks().filter { it.status == ParserStatus.VERIFIED }
        _deviceDiagnostics.value = DeviceDiagnosticFacts(
            online = connectivity?.let { it.getNetworkCapabilities(it.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true },
            bluetoothAudioAvailable = audio?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.any {
                isBluetoothOutput(it.type)
            },
            backgroundRestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) am?.isBackgroundRestricted else null,
            installedVerifiedBankIds = verifiedBanks.filter { bank ->
                bank.verifiedSources.keys.any { pkg ->
                    val signature = NotificationAccessHelper.getSigningCertSha256(app, pkg)
                    app.bankRegistry.findVerifiedBank(pkg, signature)?.bankId == bank.bankId
                }
            }.mapTo(mutableSetOf()) { it.bankId },
            checkedAtMs = System.currentTimeMillis(),
        )
    }

    fun shareDiagnosticSummary(summary: String) {
        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, summary)
        app.startActivity(Intent.createChooser(share, "Chia sẻ chẩn đoán").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun checkBackend() {
        refreshDiagnostics()
        syncEntitlementFromServer()
    }

    fun openTtsSettings() {
        try {
            app.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            returningFromTtsSettings = true
        } catch (_: android.content.ActivityNotFoundException) {
            _toastMessage.value = "Hãy tìm mục Chuyển văn bản thành giọng nói trong Cài đặt Android."
        } catch (_: SecurityException) {
            _toastMessage.value = "Thiết bị hạn chế mở cài đặt giọng đọc từ ứng dụng."
        }
    }

    fun openBluetoothSettings() {
        try {
            app.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: android.content.ActivityNotFoundException) {
            _toastMessage.value = "Thiết bị chưa có mục cài đặt Bluetooth."
        } catch (_: SecurityException) {
            _toastMessage.value = "Thiết bị hạn chế mở cài đặt Bluetooth từ ứng dụng."
        }
    }

    fun clearMessage() {
        _toastMessage.value = null
    }

    fun completeOnboarding(consentGranted: Boolean) {
        val uid = app.session.currentUid ?: return
        viewModelScope.launch {
            app.setNotificationConsent(uid, consentGranted, startSetup = true)
            if (!consentGranted) {
                _toastMessage.value = "Bạn đã từ chối quyền nghe thông báo. Có thể bật lại trong Cài đặt."
            }
        }
    }

    fun advanceSetup(step: SetupStep) {
        val uid = app.session.currentUid ?: return
        viewModelScope.launch {
            if (app.session.currentUid == uid) app.preferencesRepository.advanceSetup(uid, step)
        }
    }

    fun setNotificationConsent(granted: Boolean) {
        val uid = app.session.currentUid ?: return
        viewModelScope.launch {
            app.setNotificationConsent(uid, granted)
        }
    }

    fun toggleBank(bankId: String, enabled: Boolean) {
        viewModelScope.launch {
            app.toggleBank(bankId, enabled)
        }
    }

    fun openNotificationAccessSettings() {
        if (!NotificationAccessHelper.openNotificationAccessSettings(app)) {
            _toastMessage.value = "Thiết bị không mở được cài đặt quyền thông báo. Hãy tìm mục này trong Cài đặt Android."
        }
    }

    fun startMerchantSession() {
        val account = app.session.currentAccount ?: return
        viewModelScope.launch {
            if (app.session.currentAccount != account) return@launch
            app.repository.startMerchantSession(account.uid)
            if (app.session.currentAccount != account) return@launch
            app.setAnnouncementsPaused(account, false)
            _toastMessage.value = "Đã bắt đầu phiên bán hàng."
        }
    }

    fun togglePauseAnnouncements(paused: Boolean) {
        val account = app.session.currentAccount ?: return
        viewModelScope.launch {
            if (app.session.currentAccount != account) return@launch
            if (paused) app.setAnnouncementsPaused(account, true)
            uiState.value.latestSession?.let { sess ->
                if (sess.accountUid == account.uid && sess.status != MerchantSessionStatus.ENDED.name) {
                    app.repository.updateMerchantSessionStatus(
                        account.uid,
                        sess.sessionId,
                        if (paused) MerchantSessionStatus.PAUSED else MerchantSessionStatus.ACTIVE,
                    )
                }
            }
            if (!paused && app.session.currentAccount == account) app.setAnnouncementsPaused(account, false)
            _toastMessage.value = if (paused) "Đã tạm dừng đọc thông báo." else "Đã tiếp tục đọc thông báo."
        }
    }

    fun endMerchantSession() {
        val account = app.session.currentAccount ?: return
        viewModelScope.launch {
            if (app.session.currentAccount != account) return@launch
            uiState.value.latestSession?.takeIf { it.accountUid == account.uid }?.let { sess ->
                app.repository.updateMerchantSessionStatus(account.uid, sess.sessionId, MerchantSessionStatus.ENDED)
            }
            _toastMessage.value = "Đã kết thúc phiên bán hàng."
        }
    }

    /**
     * Safe Test Mode (FR20):
     * Speaks a clearly labeled synthetic announcement starting with "Thông báo thử nghiệm."
     * NEVER inserts into Room transactions, statistics, or order matching.
     */
    fun triggerSafeTestAnnouncement(
        sampleAmountVnd: Long = 150_000L,
        template: String? = null,
        voice: SpeechVoiceSettings? = null,
    ) {
        if (template != null && SpeechTemplateValidator.validated(template) == null) {
            _toastMessage.value = SpeechTemplateValidator.INVALID_MESSAGE
            return
        }
        val ttsStatus = app.ttsEngine.status.value
        if (!ttsStatus.vietnameseAvailable) {
            _toastMessage.value = ttsStatus.lastError ?: "Giọng đọc đang khởi tạo. Vui lòng thử lại."
            return
        }
        val message = if (template == null) AnnouncementFormatter.formatSafeTest(sampleAmountVnd)
        else AnnouncementFormatter.formatIncoming(sampleAmountVnd, "ngân hàng", template)
        val generation = app.speechQueue.generation()
        val account = app.session.currentAccount
        viewModelScope.launch {
            val enqueued = app.speechQueue.enqueue(
                SpeechItem(
                    id = "test_${UUID.randomUUID()}",
                    text = message,
                    isTest = true,
                    voice = voice,
                    stillCurrent = {
                        app.session.currentAccount == account &&
                            (template == null || SpeechTemplateValidator.validated(template) != null)
                    },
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
        val validated = SpeechTemplateValidator.validated(template)
        if (validated == null) {
            _toastMessage.value = SpeechTemplateValidator.INVALID_MESSAGE
            return
        }
        viewModelScope.launch {
            app.preferencesRepository.updateSpeechSettings(rate, pitch, validated)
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
        val uid = app.session.currentUid ?: return
        viewModelScope.launch {
            if (app.session.currentUid != uid) return@launch
            app.repository.deleteTransaction(uid, id)
            _toastMessage.value = "Đã xóa bản ghi."
        }
    }

    fun clearAllHistory() {
        val uid = app.session.currentUid ?: return
        if (uiState.value.accountUid != uid) return
        viewModelScope.launch {
            if (app.session.currentUid != uid) return@launch
            app.repository.clearAllHistory(uid)
            _toastMessage.value = "Đã xóa lịch sử giao dịch của tài khoản này."
        }
    }

    fun shareCsvExport(sessionId: String? = null) {
        val state = uiState.value
        val uid = app.session.currentUid ?: return
        if (state.accountUid != uid) return
        val records = if (sessionId == null) state.transactions else state.transactions.filter { it.sessionId == sessionId }
        val csv = CsvExporter.export(records)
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

    fun openPlaySubscriptions() {
        val uri = "https://play.google.com/store/account/subscriptions".toUri()
        try {
            app.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: android.content.ActivityNotFoundException) {
            _toastMessage.value = "Mở Google Play và vào mục Thanh toán và gói thuê bao để quản lý gói."
        } catch (_: SecurityException) {
            _toastMessage.value = "Thiết bị hạn chế mở trang quản lý gói Google Play."
        }
    }

    fun purchaseSubscription(activity: Activity, product: SubscriptionProductUi) {
        val uid = app.session.currentUid ?: return
        val accountId = MessageDigest.getInstance("SHA-256")
            .digest(uid.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        app.billingManager.launchSubscriptionPurchase(activity, product, accountId)
    }

    fun restorePurchases() {
        app.billingManager.restorePurchases()
    }

    fun signIn(activity: Activity) {
        if (!_signInBusy.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                app.session.signIn(activity, app::invalidateAccountEntitlement)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val connectivity = app.getSystemService(ConnectivityManager::class.java)
                val error = googleSignInError(failure, offline = connectivity != null && connectivity.activeNetwork == null)
                if (BuildConfig.DEBUG) android.util.Log.d("PaymentAlertAuth", error.name)
                _toastMessage.value = error.messageVi
            } finally {
                _signInBusy.value = false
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

    private var supportAccount: AccountIdentity? = null
    private val supportRetryKeys = mutableMapOf<SupportTopic, String>()

    fun submitSupport(topic: SupportTopic) {
        val account = app.session.currentAccount ?: return
        if (!_supportInProgress.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                if (supportAccount != account) {
                    supportRetryKeys.clear()
                    supportAccount = account
                }
                val token = app.session.idTokenFor(account.uid)
                if (app.session.currentAccount != account) return@launch
                val key = supportRetryKeys.getOrPut(topic) { UUID.randomUUID().toString() }
                val result = app.entitlementApiClient.submitSupport(token, topic, BuildConfig.VERSION_NAME, key)
                if (result is ApiResult.Success || (result is ApiResult.Error && !result.retryable && result.code != "INVALID_RESPONSE")) {
                    supportRetryKeys.remove(topic)
                }
                if (app.session.currentAccount == account) {
                    _toastMessage.value = when (result) {
                        is ApiResult.Error -> result.messageVi
                        is ApiResult.Success -> "Đã gửi yêu cầu hỗ trợ. Mã yêu cầu: ${result.data}"
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (app.session.currentAccount == account) {
                    _toastMessage.value = "Không thể xác thực để gửi yêu cầu. Vui lòng thử lại."
                }
            } finally {
                _supportInProgress.value = false
            }
        }
    }

    fun syncEntitlementFromServer() {
        val account = app.session.currentAccount ?: return
        if (app.accountSync.value.let { it.account == account && it.result == null }) return
        viewModelScope.launch {
            val result = app.requestAccountEntitlement()
            if (app.session.currentAccount == account) _toastMessage.value =
                if (result is ApiResult.Success) "Đã đồng bộ thông tin tài khoản." else backendReading(result).reason
        }
    }
}

private fun isBluetoothOutput(type: Int): Boolean =
    type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
        type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)) ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && type == AudioDeviceInfo.TYPE_BLE_BROADCAST)
