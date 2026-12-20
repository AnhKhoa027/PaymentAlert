package vn.paymentalert.app

import android.app.Application
import androidx.room.Room
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import vn.paymentalert.app.data.PaymentAlertRepository
import vn.paymentalert.app.data.local.PaymentAlertDatabase
import vn.paymentalert.app.data.local.PreferencesRepository
import vn.paymentalert.app.data.remote.ApiResult
import vn.paymentalert.app.data.remote.EntitlementApiClient
import vn.paymentalert.app.data.remote.FirebaseSession
import vn.paymentalert.engine.model.EntitlementSnapshot
import vn.paymentalert.app.service.AndroidVietnameseTtsEngine
import vn.paymentalert.app.service.GooglePlayBillingManager
import vn.paymentalert.app.service.NotificationAccessHelper
import vn.paymentalert.app.service.PaymentNotificationListenerService
import vn.paymentalert.engine.entitlement.EntitlementStateMachine
import vn.paymentalert.engine.parser.BankRegistry
import vn.paymentalert.engine.parser.ExperimentalVietnameseBankParser
import vn.paymentalert.engine.pipeline.NotificationProcessingPipeline
import vn.paymentalert.engine.speech.SpeechQueueCoordinator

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

    private val entitlementLock = Mutex()
    private var entitlementGeneration = 0L

    internal suspend fun invalidateAccountEntitlement(uid: String) = entitlementLock.withLock {
        entitlementGeneration++
        preferencesRepository.clearEntitlementCache(uid)
    }

    internal suspend fun requestAccountEntitlement(
        request: suspend (String) -> ApiResult<EntitlementSnapshot>,
    ): ApiResult<EntitlementSnapshot> {
        val uid = session.currentUid ?: return ApiResult.Error("UNAUTHENTICATED", "Vui lòng đăng nhập Google.")
        val generation = entitlementLock.withLock { entitlementGeneration }
        val token = try {
            session.idTokenFor(uid)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: FirebaseAuthInvalidUserException) {
            invalidateAccountEntitlement(uid)
            return ApiResult.Error("UNAUTHENTICATED", "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.")
        } catch (_: Exception) {
            return ApiResult.Error("AUTH_UNAVAILABLE", "Không thể xác thực phiên đăng nhập. Vui lòng thử lại.")
        }
        val result = request(token)
        return entitlementLock.withLock {
            if (session.currentUid != uid || generation != entitlementGeneration) {
                return@withLock ApiResult.Error("ACCOUNT_CHANGED", "Quyền sử dụng đã thay đổi. Vui lòng thử lại.")
            }
            when (result) {
                is ApiResult.Success -> {
                    val current = preferencesRepository.preferencesFlow.first().entitlementFor(uid)
                    if (EntitlementStateMachine.shouldUpdateCache(current, result.data)) {
                        preferencesRepository.updateEntitlementCache(uid, result.data)
                    } else if (current != result.data) {
                        return@withLock result.copy(data = current)
                    }
                }
                is ApiResult.Error -> if (result.httpStatus == 401 || result.httpStatus == 403) {
                    entitlementGeneration++
                    preferencesRepository.clearEntitlementCache(uid)
                } else Unit
            }
            result
        }
    }

    override fun onCreate() {
        super.onCreate()
        session = FirebaseSession(this)
        database = Room.databaseBuilder(
            this,
            PaymentAlertDatabase::class.java,
            "paymentalert.db",
        ).build()
        repository = PaymentAlertRepository(
            transactionDao = database.transactionDao(),
            sessionDao = database.merchantSessionDao(),
        )
        preferencesRepository = PreferencesRepository(this)
        bankRegistry = BankRegistry()
        ttsEngine = AndroidVietnameseTtsEngine(this).also { it.initialize() }
        applicationScope.launch(Dispatchers.Main) {
            preferencesRepository.preferencesFlow
                .map { it.speechRate to it.speechPitch }
                .distinctUntilChanged()
                .collect { (rate, pitch) -> ttsEngine.updateVoiceSettings(rate, pitch) }
        }
        speechQueue = SpeechQueueCoordinator(maxQueueSize = 20, canSpeak = { item ->
            if (item.isTest) {
                true
            } else {
                val prefs = preferencesRepository.preferencesFlow.first()
                prefs.notificationConsentGranted && !prefs.announcementsPaused &&
                    PaymentNotificationListenerService.isConnected.value &&
                    NotificationAccessHelper.isNotificationAccessGranted(this) &&
                    EntitlementStateMachine.canProcessNotifications(
                        prefs.entitlementFor(session.currentUid), System.currentTimeMillis(),
                    )
            }
        }) { id, isTest, status ->
            if (!isTest) {
                applicationScope.launch {
                    repository.updateAnnouncementStatus(id, status)
                }
            }
        }
        pipeline = NotificationProcessingPipeline(
            bankRegistry = bankRegistry,
            parserFactory = { bankId ->
                bankRegistry.findById(bankId)?.let { ExperimentalVietnameseBankParser(it) }
            },
            store = repository,
        )
        entitlementApiClient = EntitlementApiClient(
            baseUrlProvider = { BuildConfig.API_BASE_URL },
            allowLocalHttpForDebug = BuildConfig.DEBUG,
        )
        billingManager = GooglePlayBillingManager(
            context = this,
            onPurchaseTokenReadyForServerVerification = { purchaseToken, productId ->
                applicationScope.launch {
                    val result = requestAccountEntitlement { token ->
                        entitlementApiClient.verifyPurchase(token, purchaseToken, productId, packageName.removeSuffix(".debug"))
                    }
                    if (result is ApiResult.Error) billingManager.showVerificationError(result.messageVi)
                }
            },
        )
    }
}
