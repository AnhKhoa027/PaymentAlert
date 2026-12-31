package vn.paymentalert.app

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.database.sqlite.SQLiteException
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.room.Room
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import vn.paymentalert.app.data.PaymentAlertRepository
import vn.paymentalert.app.data.local.PaymentAlertDatabase
import vn.paymentalert.app.data.local.PreferencesRepository
import vn.paymentalert.app.data.local.AppPreferences
import vn.paymentalert.app.data.remote.ApiResult
import vn.paymentalert.app.data.remote.AccountEntitlementCoordinator
import vn.paymentalert.app.data.remote.AccountIdentity
import vn.paymentalert.app.data.remote.EntitlementApiClient
import vn.paymentalert.app.data.remote.FirebaseSession
import vn.paymentalert.engine.model.EntitlementSnapshot
import vn.paymentalert.engine.model.EntitlementState
import vn.paymentalert.engine.model.AnnouncementStatus
import vn.paymentalert.engine.model.PipelineResult
import vn.paymentalert.app.service.AndroidVietnameseTtsEngine
import vn.paymentalert.app.service.GooglePlayBillingManager
import vn.paymentalert.app.service.NotificationAccessHelper
import vn.paymentalert.app.service.PaymentNotificationListenerService
import vn.paymentalert.engine.entitlement.EntitlementStateMachine
import vn.paymentalert.engine.parser.BankRegistry
import vn.paymentalert.engine.parser.BankNotificationParser
import vn.paymentalert.engine.pipeline.NotificationProcessingPipeline
import vn.paymentalert.engine.speech.SpeechQueueCoordinator
import java.io.IOException

class PaymentAlertApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: PaymentAlertDatabase
        private set
    lateinit var repository: PaymentAlertRepository
        private set
    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var bankRegistry: BankRegistry
        private set
    lateinit var ttsEngine: AndroidVietnameseTtsEngine
        private set
    lateinit var speechQueue: SpeechQueueCoordinator
        private set
    lateinit var pipeline: NotificationProcessingPipeline
        private set
    lateinit var entitlementApiClient: EntitlementApiClient
        private set
    lateinit var billingManager: GooglePlayBillingManager
        private set

    internal lateinit var session: FirebaseSession
        private set

    private lateinit var accountEntitlement: AccountEntitlementCoordinator
    private val _entitlementChanges = MutableStateFlow(0L)
    internal val entitlementChanges = _entitlementChanges.asStateFlow()
    private val _acceptedEvents = MutableSharedFlow<AcceptedEventSignal>(
        replay = 0,
        extraBufferCapacity = 8,
    )
    internal val acceptedEvents = _acceptedEvents.asSharedFlow()
    private val speechStatuses = Channel<Pair<String, AnnouncementStatus>>(Channel.UNLIMITED)

    internal fun updateAnnouncementSkipped(id: String) {
        speechStatuses.trySend(id to AnnouncementStatus.SKIPPED)
    }

    internal suspend fun notifyTransactionResult(result: PipelineResult, account: AccountIdentity) {
        if (session.currentAccount != account) return
        val signal = result.acceptedEventSignal(account.uid, account.generation) ?: return
        _acceptedEvents.emit(signal)
    }

    internal data class AccountSync(val account: AccountIdentity? = null, val revision: Long = 0, val result: ApiResult<*>? = null)
    private val _accountSync = MutableStateFlow(AccountSync())
    internal val accountSync = _accountSync.asStateFlow()

    private fun internetAvailable(): Boolean =
        getSystemService(ConnectivityManager::class.java)?.activeNetwork != null
    private val speechSettings = Mutex()
    @Volatile private var speechPreferences: AppPreferences? = null
    @Volatile private var revokedConsentUids: Set<String> = emptySet()
    @Volatile private var disabledBankIds: Set<String> = emptySet()
    @Volatile private var pauseOverrides: Map<String, Boolean> = emptyMap()
    private val bootCount by lazy {
        Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1).takeIf { it >= 0 }
    }

    internal fun verifiedNow(snapshot: EntitlementSnapshot): Long? =
        accountEntitlement.verifiedNow(snapshot)

    private fun stopForEntitlementLoss() {
        speechQueue.cancel()
        _entitlementChanges.update { it + 1 }
    }

    internal fun hasNotificationConsent(prefs: AppPreferences): Boolean {
        val uid = session.currentUid ?: return false
        return uid !in revokedConsentUids && prefs.notificationConsentFor(uid)
    }

    internal fun announcementsPaused(prefs: AppPreferences, uid: String?): Boolean =
        pauseOverrides[uid] ?: prefs.announcementsPausedFor(uid)

    internal fun canProcessBank(account: AccountIdentity, bankId: String): Boolean {
        val prefs = speechPreferences ?: return false
        if (session.currentAccount != account || !hasNotificationConsent(prefs) || announcementsPaused(prefs, account.uid) ||
            bankId in disabledBankIds || bankId !in prefs.enabledBankIds ||
            !PaymentNotificationListenerService.isConnected.value ||
            !NotificationAccessHelper.isNotificationAccessGranted(this)
        ) return false
        val entitlement = prefs.entitlementFor(account.uid)
        return verifiedNow(entitlement)?.let { EntitlementStateMachine.canProcessNotifications(entitlement, it) } == true
    }

    internal suspend fun toggleBank(bankId: String, enabled: Boolean) = speechSettings.withLock {
        if (bankRegistry.findById(bankId) == null) return@withLock
        if (!enabled) {
            disabledBankIds = disabledBankIds + bankId
            speechQueue.cancel()
        }
        preferencesRepository.toggleBank(bankId, enabled)
        if (enabled) disabledBankIds = disabledBankIds - bankId
    }

    internal suspend fun setNotificationConsent(accountUid: String, granted: Boolean, startSetup: Boolean = false) =
        speechSettings.withLock {
            if (session.currentUid != accountUid) return@withLock
            if (!granted) {
                revokedConsentUids = revokedConsentUids + accountUid
                speechQueue.cancel()
            }
            preferencesRepository.setNotificationConsent(accountUid, granted, startSetup)
            if (granted) revokedConsentUids = revokedConsentUids - accountUid
        }

    internal suspend fun setAnnouncementsPaused(account: AccountIdentity, paused: Boolean) = speechSettings.withLock {
        if (session.currentAccount != account) return@withLock
        if (paused) {
            pauseOverrides = pauseOverrides + (account.uid to true)
            speechQueue.cancel()
        }
        preferencesRepository.setAnnouncementsPaused(account.uid, paused)
        pauseOverrides = pauseOverrides + (account.uid to paused)
    }

    internal suspend fun invalidateAccountEntitlement(account: AccountIdentity) =
        accountEntitlement.invalidate(account)

    internal suspend fun signOut() {
        withContext(NonCancellable) {
            val account = session.currentAccount
            if (account == null) session.signOutFirebase()
            else accountEntitlement.invalidate(account, beforeClear = session::signOutFirebase)
        }
        session.clearCredentialState()
    }

    internal suspend fun requestAccountEntitlement(
        account: AccountIdentity? = session.currentAccount,
        mutation: (suspend (String) -> ApiResult<EntitlementSnapshot>)? = null,
    ): ApiResult<EntitlementSnapshot> {
        if (account == null) return ApiResult.Error("UNAUTHENTICATED", "Vui lòng đăng nhập Google.")
        if (session.currentAccount != account) return ApiResult.Error("ACCOUNT_CHANGED", "Vui lòng thử lại.")
        val pending = if (mutation == null) _accountSync.updateAndGet {
            AccountSync(account, it.revision + 1)
        } else null
        try {
            val result = accountEntitlement.refresh { current ->
                if (current != account) return@refresh ApiResult.Error("ACCOUNT_CHANGED", "Vui lòng thử lại.")
                fetchAccountEntitlement(account, mutation)
            }
            if (pending != null) _accountSync.compareAndSet(pending, pending.copy(result = result))
            return result
        } finally {
            if (pending != null) {
                val interrupted = ApiResult.Error("SYNC_INTERRUPTED", "Chưa thể kết nối máy chủ. Vui lòng thử lại.")
                _accountSync.compareAndSet(pending, pending.copy(result = interrupted))
            }
        }
    }

    private suspend fun fetchAccountEntitlement(
        account: AccountIdentity,
        mutation: (suspend (String) -> ApiResult<EntitlementSnapshot>)?,
    ): ApiResult<EntitlementSnapshot> {
        if (BuildConfig.API_BASE_URL.isBlank()) {
            return ApiResult.Error("BACKEND_UNCONFIGURED", "Chưa thể kết nối máy chủ. Vui lòng thử lại.")
        }
        if (!internetAvailable()) {
            return ApiResult.Error("OFFLINE", "Không có kết nối Internet.", retryable = true)
        }
        val token = try {
            session.idTokenFor(account.uid)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: FirebaseAuthInvalidUserException) {
            return ApiResult.Error("UNAUTHENTICATED", "Phiên đăng nhập đã hết hạn.", 401)
        } catch (_: Exception) {
            return if (internetAvailable()) ApiResult.Error("AUTH_UNAVAILABLE", "Chưa thể xác thực tài khoản. Vui lòng thử lại.")
            else ApiResult.Error("OFFLINE", "Không có kết nối Internet.", retryable = true)
        }
        if (session.currentAccount != account) {
            return ApiResult.Error("ACCOUNT_CHANGED", "Quyền sử dụng đã thay đổi. Vui lòng thử lại.")
        }
        val verified = mutation?.invoke(token)
        if (verified != null && (verified !is ApiResult.Success || verified.data.state != EntitlementState.TRIAL_ACTIVE)) {
            return verified
        }
        return entitlementApiClient.synchronizeAccount(token)
    }

    override fun onCreate() {
        super.onCreate()
        session = FirebaseSession(this)
        database = Room.databaseBuilder(
            this,
            PaymentAlertDatabase::class.java,
            "paymentalert.db",
        ).addMigrations(PaymentAlertDatabase.migration1To2).build()
        repository = PaymentAlertRepository(database)
        preferencesRepository = PreferencesRepository(this)
        accountEntitlement = AccountEntitlementCoordinator(
            currentAccount = { session.currentAccount },
            read = { uid -> preferencesRepository.preferencesFlow.first().entitlementFor(uid) },
            write = preferencesRepository::updateEntitlementCache,
            clear = preferencesRepository::clearEntitlementCache,
            elapsedMs = SystemClock::elapsedRealtime,
            bootCount = { bootCount },
            onAccessLost = ::stopForEntitlementLoss,
            onVerificationChanged = { _entitlementChanges.update { it + 1 } },
        )
        bankRegistry = BankRegistry()
        ttsEngine = AndroidVietnameseTtsEngine(this).also { it.initialize() }
        applicationScope.launch(Dispatchers.Main) {
            preferencesRepository.preferencesFlow
                .map { it.speechRate to it.speechPitch }
                .distinctUntilChanged()
                .collect { (rate, pitch) -> ttsEngine.updateVoiceSettings(rate, pitch) }
        }
        applicationScope.launch {
            for ((id, status) in speechStatuses) {
                try {
                    repository.updateAnnouncementStatus(id, status)
                } catch (_: IOException) {
                    // Continue updating subsequent announcements after a transient storage error.
                } catch (_: SQLiteException) {
                    // A history write failure must not stop processing later announcements.
                }
            }
        }
        speechQueue = SpeechQueueCoordinator(maxQueueSize = 20, canSpeak = { item ->
            if (item.isTest) {
                true
            } else {
                val prefs = speechPreferences ?: return@SpeechQueueCoordinator false
                hasNotificationConsent(prefs) && !announcementsPaused(prefs, session.currentUid) &&
                    PaymentNotificationListenerService.isConnected.value &&
                    NotificationAccessHelper.isNotificationAccessGranted(this) &&
                    prefs.entitlementFor(session.currentUid).let { snapshot ->
                        verifiedNow(snapshot)?.let { EntitlementStateMachine.canProcessNotifications(snapshot, it) } == true
                    }
            }
        }) { id, isTest, status ->
            if (!isTest) speechStatuses.trySend(id to status)
        }
        applicationScope.launch {
            preferencesRepository.preferencesFlow.collect { speechPreferences = it }
        }
        applicationScope.launch {
            combine(preferencesRepository.preferencesFlow, session.account, entitlementChanges) { prefs, account, _ ->
                prefs.entitlementFor(account?.uid)
            }.collectLatest { snapshot ->
                val now = verifiedNow(snapshot) ?: return@collectLatest
                if (EntitlementStateMachine.canProcessNotifications(snapshot, now)) {
                    val leaseRemaining = snapshot.maxOfflineCacheTtlMs - (now - snapshot.lastSyncedAtUtcMs!!)
                    val expiresIn = snapshot.validUntilUtcMs!! - now
                    delay(minOf(leaseRemaining, expiresIn))
                    if (verifiedNow(snapshot)?.let { EntitlementStateMachine.canProcessNotifications(snapshot, it) } != true) {
                        stopForEntitlementLoss()
                    }
                }
            }
        }
        contentResolver.registerContentObserver(
            NotificationAccessHelper.accessSettingUri,
            false,
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    if (!NotificationAccessHelper.isNotificationAccessGranted(this@PaymentAlertApplication)) {
                        speechQueue.cancel()
                    }
                }
            },
        )
        ContextCompat.registerReceiver(this, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val changedPackage = intent.data?.schemeSpecificPart ?: return
                if (bankRegistry.allBanks().any { changedPackage in it.verifiedSources }) {
                    speechQueue.cancel()
                }
            }
        }, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        pipeline = NotificationProcessingPipeline(
            bankRegistry = bankRegistry,
            parserFactory = verifiedBankParsers::get,
            store = repository,
        )
        entitlementApiClient = EntitlementApiClient(
            baseUrlProvider = { BuildConfig.API_BASE_URL },
            allowLocalHttpForDebug = BuildConfig.DEBUG && BuildConfig.AUTH_EMULATOR_ENABLED,
            internetAvailable = ::internetAvailable,
        )
        val initialAccount = session.account.value
        applicationScope.launch {
            var previous = initialAccount
            session.account.collect { account ->
                val prior = previous
                if (account != prior) {
                    stopForEntitlementLoss()
                    if (prior != null) accountEntitlement.discardPrevious(prior)
                }
                previous = account
                if (account != null) launch { requestAccountEntitlement() }
            }
        }
        getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    applicationScope.launch { requestAccountEntitlement() }
                }

                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                        applicationScope.launch { requestAccountEntitlement() }
                    }
                }
            },
        )
        billingManager = GooglePlayBillingManager(
            context = this,
            currentAccount = { session.currentAccount },
            onPurchaseTokenReadyForServerVerification = { account, purchaseToken, productId ->
                applicationScope.launch {
                    val result = requestAccountEntitlement(account) { token ->
                        entitlementApiClient.verifyPurchase(token, purchaseToken, productId, packageName)
                    }
                    val message = when (result) {
                        is ApiResult.Success -> EntitlementStateMachine.statusLabelVi(result.data.state)
                        is ApiResult.Error -> result.messageVi
                    }
                    billingManager.showVerificationResult(account, message)
                }
            },
        )
    }
}

// Register only bank-specific parsers that have passed the authorized evidence workflow.
private val verifiedBankParsers = emptyMap<String, BankNotificationParser>()
