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

data class SubscriptionProductUi(
    val productId: String,
    val title: String,
    val formattedPrice: String,
    val billingPeriod: String,
    val basePlanId: String,
)

/**
 * Direct Google Play Billing Library 9.2.1 manager.
 * - Always displays prices coming from Play Billing [ProductDetails], NEVER hardcoded values.
 * - Supports querying products, launching purchase flow, and restoring existing subscriptions.
 * - NEVER grants permanent entitlements on the client: purchase tokens are always forwarded
 *   to backend `POST /v1/purchases/verify` for server-side verification.
 */
class GooglePlayBillingManager(
    context: Context,
    private val productPeriods: Map<String, String> = mapOf("paymentalert_monthly" to "P1M", "paymentalert_annual" to "P1Y"),
    private val onPurchaseTokenReadyForServerVerification: (purchaseToken: String, productId: String) -> Unit = { _, _ -> },
) {
    private val _products = MutableStateFlow<List<SubscriptionProductUi>>(emptyList())
    val products: StateFlow<List<SubscriptionProductUi>> = _products.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private data class PlayOffer(val details: ProductDetails, val token: String, val ui: SubscriptionProductUi)
    @Volatile private var offersById = emptyMap<String, PlayOffer>()
    private val handler = Handler(Looper.getMainLooper())
    private var catalogGeneration = 0L
    private val connectionLock = Any()
    private val connectedActions = mutableListOf<() -> Unit>()

    private val appContext = context.applicationContext
    @Volatile private var billingClient = createBillingClient()

    private fun createBillingClient(): BillingClient = BillingClient.newBuilder(appContext)
        .setListener { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
                forwardPurchasesForVerification(purchases)
            } else if (billingResult.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
                _statusMessage.value = "Không thể hoàn tất giao dịch Google Play (mã ${billingResult.responseCode})."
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
        _statusMessage.value = "Đang tải giá từ Google Play…"
        handler.postDelayed({
            if (catalogGeneration == generation) {
                catalogGeneration++
                if (!billingClient.isReady) resetConnection()
                _statusMessage.value = "Gói này hiện chưa khả dụng"
            }
        }, 12_000)
        ensureConnected {
            if (catalogGeneration != generation) return@ensureConnected
            _statusMessage.value = "Đang tải giá từ Google Play…"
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
                _statusMessage.value = "Google Play chưa trả về gói tháng hoặc năm khả dụng cho tài khoản này."
            } else {
                _statusMessage.value = null
            }
        } else {
            offersById = emptyMap()
            _products.value = emptyList()
            _statusMessage.value = "Gói này hiện chưa khả dụng"
        }
    }

    fun launchSubscriptionPurchase(activity: Activity, product: SubscriptionProductUi, accountId: String): Boolean {
        val offer = offersById[product.productId]
        if (offer == null || offer.ui != product) {
            _statusMessage.value = "Chưa tải được thông tin gói từ Google Play. Vui lòng thử tải lại giá gói."
            return false
        }
        val flowParams = BillingFlowParams.newBuilder()
            .setObfuscatedAccountId(accountId)
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(offer.details)
                        .setOfferToken(offer.token)
                        .build(),
                ),
            )
            .build()
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _statusMessage.value = "Không thể mở thanh toán Google Play (mã ${result.responseCode})."
            return false
        }
        return true
    }

    fun showVerificationError(message: String) {
        _statusMessage.value = message
    }

    fun restorePurchases() {
        ensureConnected {
            val params = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
            billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
                if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                    _statusMessage.value = "Không thể khôi phục giao dịch mua (mã ${billingResult.responseCode})."
                    return@queryPurchasesAsync
                }
                if (purchases.isEmpty()) {
                    _statusMessage.value = "Không tìm thấy gói thuê bao đang hoạt động trên tài khoản Google Play này."
                } else {
                    forwardPurchasesForVerification(purchases)
                }
            }
        }
    }

    private fun forwardPurchasesForVerification(purchases: List<Purchase>) {
        var forwarded = 0
        purchases.forEach { purchase ->
            if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                @Suppress("DEPRECATION")
                val productId = purchase.products.firstOrNull()
                if (!productId.isNullOrBlank()) {
                    forwarded++
                    onPurchaseTokenReadyForServerVerification(purchase.purchaseToken, productId)
                }
            } else if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
                _statusMessage.value = "Giao dịch đang chờ thanh toán hoàn tất trên Google Play."
            }
        }
        if (forwarded > 0) {
            _statusMessage.value = "Đã gửi $forwarded giao dịch mua đến máy chủ để xác minh."
        }
    }

    private fun resetConnection() {
        val previous = synchronized(connectionLock) {
            connectedActions.clear()
            billingClient.also { billingClient = createBillingClient() }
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
        _statusMessage.value = "Đang kết nối Google Play…"
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                val actions = synchronized(connectionLock) {
                    if (billingClient !== client) return
                    connectedActions.toList().also { connectedActions.clear() }
                }
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    actions.forEach { it() }
                } else {
                    _statusMessage.value = "Chưa kết nối được Google Play Billing (cần cài từ Play Console / tài khoản thử nghiệm)."
                }
            }

            override fun onBillingServiceDisconnected() {
                synchronized(connectionLock) {
                    if (billingClient !== client) return
                    connectedActions.clear()
                }
                handler.post {
                    if (billingClient !== client) return@post
                    catalogGeneration++
                    offersById = emptyMap()
                    _products.value = emptyList()
                    _statusMessage.value = "Gói này hiện chưa khả dụng"
                }
            }
        })
    }

    fun endConnection() {
        billingClient.endConnection()
    }
}
