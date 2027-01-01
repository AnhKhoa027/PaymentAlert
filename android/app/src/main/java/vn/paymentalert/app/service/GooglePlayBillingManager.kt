package vn.paymentalert.app.service

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import vn.paymentalert.app.data.remote.AccountIdentity
import java.security.MessageDigest

data class SubscriptionProductUi(
    val productId: String,
    val title: String,
    val formattedPrice: String,
    val billingPeriod: String,
    val basePlanId: String,
)

internal fun playAccountId(uid: String): String = MessageDigest.getInstance("SHA-256")
    .digest(uid.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

internal data class BillingPurchaseFlow(val account: AccountIdentity, val productId: String)
internal data class BillingStatus(val text: String, val account: AccountIdentity? = null)

internal fun billingCallbackAccount(
    launched: BillingPurchaseFlow?,
    pending: AccountIdentity?,
    obfuscatedAccountId: String?,
    productIds: Set<String>,
): AccountIdentity? {
    if (pending != null) return pending.takeIf { playAccountId(it.uid) == obfuscatedAccountId }
    return launched?.takeIf {
        it.productId in productIds && playAccountId(it.account.uid) == obfuscatedAccountId
    }?.account
}

// Play Billing exposes the product IDs on Purchase through this compatibility accessor.
@Suppress("DEPRECATION")
private fun Purchase.subscriptionProductIds(): Set<String> = products.toSet()

/**
 * Direct Google Play Billing Library 9.2.1 manager.
 * - Always displays prices coming from Play Billing [ProductDetails], NEVER hardcoded values.
 * - Supports querying products, launching purchase flow, and restoring existing subscriptions.
 * - NEVER grants permanent entitlements on the client: purchase tokens are always forwarded
 *   to backend `POST /v1/purchases/verify` for server-side verification.
 */
class GooglePlayBillingManager internal constructor(
    context: Context,
    private val currentAccount: () -> AccountIdentity?,
    private val productPeriods: Map<String, String> = mapOf("paymentalert_monthly" to "P1M", "paymentalert_annual" to "P1Y"),
    private val onPurchaseTokenReadyForServerVerification: (AccountIdentity, purchaseToken: String, productId: String) -> Unit,
) {
    private val _products = MutableStateFlow<List<SubscriptionProductUi>>(emptyList())
    val products: StateFlow<List<SubscriptionProductUi>> = _products.asStateFlow()

    private val _statusMessage = MutableStateFlow<BillingStatus?>(null)
    internal val statusMessage: StateFlow<BillingStatus?> = _statusMessage.asStateFlow()

    private data class PlayOffer(val details: ProductDetails, val token: String, val ui: SubscriptionProductUi)
    @Volatile private var offersById = emptyMap<String, PlayOffer>()
    private val handler = Handler(Looper.getMainLooper())
    private var catalogGeneration = 0L
    private val connectionLock = Any()
    private val connectedActions = mutableListOf<() -> Unit>()
    private var purchaseFlow: BillingPurchaseFlow? = null
    private val pendingAccounts = mutableMapOf<String, AccountIdentity>()
    private var connectionGeneration = 0L

    private val appContext = context.applicationContext
    @Volatile private var billingClient = createBillingClient(connectionGeneration)

    private fun createBillingClient(generation: Long): BillingClient = BillingClient.newBuilder(appContext)
        .setListener { billingResult, purchases ->
            handler.post {
                if (connectionGeneration != generation) return@post
                val flow = purchaseFlow
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && !purchases.isNullOrEmpty()) {
                    val bySession = purchases.groupBy { purchase ->
                        val pending = pendingAccounts[purchase.purchaseToken]
                        val account = billingCallbackAccount(
                            flow, pending, purchase.accountIdentifiers?.obfuscatedAccountId, purchase.subscriptionProductIds(),
                        )
                        if (account != null && pending == null) purchaseFlow = null
                        account
                    }
                    val active = currentAccount() ?: return@post
                    bySession[active]?.let { forwardPurchasesForVerification(active, it) }
                } else {
                    val account = flow?.account ?: return@post
                    purchaseFlow = null
                    if (currentAccount() != account || billingResult.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) return@post
                    _statusMessage.value = BillingStatus("Không thể hoàn tất giao dịch Google Play. Vui lòng thử lại.", account)
                }
            }
        }
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build(),
        )
        .build()

    fun connectAndQueryProducts() {
        val generation = ++catalogGeneration
        offersById = emptyMap()
        _products.value = emptyList()
        _statusMessage.value = BillingStatus("Đang tải giá từ Google Play…")
        handler.postDelayed({
            if (catalogGeneration == generation) {
                catalogGeneration++
                if (!billingClient.isReady) resetConnection()
                _statusMessage.value = BillingStatus("Gói này hiện chưa khả dụng")
            }
        }, 12_000)
        ensureConnected {
            if (catalogGeneration != generation) return@ensureConnected
            _statusMessage.value = BillingStatus("Đang tải giá từ Google Play…")
            val productList = productPeriods.keys.map { id ->
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(id)
                    .setProductType(BillingClient.ProductType.SUBS)
                    .build()
            }
            val params = QueryProductDetailsParams.newBuilder()
                .setProductList(productList)
                .build()
            billingClient.queryProductDetailsAsync(params) { queryResult, detailsResult ->
                handler.post {
                    if (catalogGeneration != generation) return@post
                    catalogGeneration++
                    publishCatalog(queryResult, detailsResult.productDetailsList)
                }
            }
        }
    }

    private fun publishCatalog(queryResult: BillingResult, details: List<ProductDetails>) {
        if (queryResult.responseCode == BillingClient.BillingResponseCode.OK) {
            val offers = details.mapNotNull { pd ->
                val period = productPeriods[pd.productId] ?: return@mapNotNull null
                val offer = pd.subscriptionOfferDetails.orEmpty()
                    .filter { candidate ->
                        val phase = candidate.pricingPhases.pricingPhaseList.singleOrNull()
                        candidate.offerId == null && candidate.offerToken.isNotBlank() &&
                            phase?.billingPeriod == period &&
                            phase.recurrenceMode == ProductDetails.RecurrenceMode.INFINITE_RECURRING
                    }
                    .minByOrNull { it.basePlanId } ?: return@mapNotNull null
                val phase = offer.pricingPhases.pricingPhaseList.single()
                val ui = SubscriptionProductUi(
                    productId = pd.productId,
                    title = pd.name,
                    formattedPrice = phase.formattedPrice,
                    billingPeriod = phase.billingPeriod,
                    basePlanId = offer.basePlanId,
                )
                PlayOffer(pd, offer.offerToken, ui)
            }
            offersById = offers.associateBy { it.ui.productId }
            _products.value = offers.map { it.ui }
            if (_products.value.isEmpty()) {
                _statusMessage.value = BillingStatus("Google Play chưa trả về gói tháng hoặc năm khả dụng cho tài khoản này.")
            } else {
                _statusMessage.value = null
            }
        } else {
            offersById = emptyMap()
            _products.value = emptyList()
            _statusMessage.value = BillingStatus("Gói này hiện chưa khả dụng")
        }
    }

    fun launchSubscriptionPurchase(activity: Activity, product: SubscriptionProductUi): Boolean {
        val account = currentAccount() ?: return false
        if (purchaseFlow != null) return false
        val offer = offersById[product.productId]
        if (offer == null || offer.ui != product) {
            _statusMessage.value = BillingStatus("Chưa tải được thông tin gói từ Google Play. Vui lòng thử tải lại giá gói.", account)
            return false
        }
        val flowParams = BillingFlowParams.newBuilder()
            .setObfuscatedAccountId(playAccountId(account.uid))
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(offer.details)
                        .setOfferToken(offer.token)
                        .build(),
                ),
            )
            .build()
        purchaseFlow = BillingPurchaseFlow(account, product.productId)
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            purchaseFlow = null
            _statusMessage.value = BillingStatus("Không thể mở Google Play. Vui lòng thử lại.", account)
            return false
        }
        return true
    }

    internal fun showVerificationResult(account: AccountIdentity, message: String) {
        if (currentAccount() != account) return
        _statusMessage.value = BillingStatus(message, account)
    }

    fun restorePurchases() {
        val account = currentAccount() ?: return
        ensureConnected {
            if (currentAccount() != account) return@ensureConnected
            val params = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
            billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
                handler.post {
                    if (currentAccount() != account) return@post
                    if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                        _statusMessage.value = BillingStatus("Không thể khôi phục gói. Vui lòng thử lại.", account)
                    } else {
                        forwardPurchasesForVerification(account, purchases)
                    }
                }
            }
        }
    }

    private fun forwardPurchasesForVerification(account: AccountIdentity, purchases: List<Purchase>) {
        val expectedAccountId = playAccountId(account.uid)
        val owned = purchases.filter { it.accountIdentifiers?.obfuscatedAccountId == expectedAccountId }
        for (purchase in owned) {
            if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
                pendingAccounts.putIfAbsent(purchase.purchaseToken, account)
            }
        }
        val purchased = owned.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        val verifications = purchased.flatMap { purchase ->
            purchase.subscriptionProductIds().filter { it in productPeriods }.map { purchase.purchaseToken to it }
        }.distinct()
        val message = when {
            verifications.isNotEmpty() -> "Đang xác minh gói với máy chủ…"
            owned.any { it.purchaseState == Purchase.PurchaseState.PENDING } -> "Giao dịch đang chờ Google Play xác nhận."
            else -> "Không tìm thấy gói để khôi phục cho tài khoản này."
        }
        _statusMessage.value = BillingStatus(message, account)
        verifications.forEach { (token, productId) ->
            onPurchaseTokenReadyForServerVerification(account, token, productId)
        }
    }

    private fun resetConnection() {
        val previous = synchronized(connectionLock) {
            connectedActions.clear()
            purchaseFlow = null
            billingClient.also { billingClient = createBillingClient(++connectionGeneration) }
        }
        previous.endConnection()
    }

    private fun ensureConnected(onReady: () -> Unit) {
        val client = billingClient
        val shouldConnect = synchronized(connectionLock) {
            if (client.isReady) null else {
                connectedActions.add(onReady)
                connectedActions.size == 1
            }
        }
        if (shouldConnect == null) {
            onReady()
            return
        }
        if (!shouldConnect) return
        _statusMessage.value = BillingStatus("Đang kết nối Google Play…")
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                val actions = synchronized(connectionLock) {
                    if (billingClient !== client) return
                    connectedActions.toList().also { connectedActions.clear() }
                }
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    actions.forEach { it() }
                } else {
                    _statusMessage.value = BillingStatus("Chưa kết nối được Google Play. Vui lòng thử lại.")
                }
            }

            override fun onBillingServiceDisconnected() {
                synchronized(connectionLock) {
                    if (billingClient !== client) return
                    connectedActions.clear()
                }
                handler.post {
                    if (billingClient !== client) return@post
                    purchaseFlow = null
                    catalogGeneration++
                    offersById = emptyMap()
                    _products.value = emptyList()
                    _statusMessage.value = BillingStatus("Gói này hiện chưa khả dụng")
                }
            }
        })
    }

    fun endConnection() {
        billingClient.endConnection()
    }
}
