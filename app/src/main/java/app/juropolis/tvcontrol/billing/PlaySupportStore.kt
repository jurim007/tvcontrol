package app.juropolis.tvcontrol.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume

/**
 * The support purchase through Google Play Billing.
 *
 * Ownership is cached so the banner doesn't flash on launch, then confirmed with Google Play on
 * start and every time the app returns; a refunded purchase brings the banner back. Purchases are
 * acknowledged as soon as they're paid, and again on the next check if that failed.
 */
internal class PlaySupportStore(context: Context) : SupportStore, PurchasesUpdatedListener {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(SupportState(owned = prefs.getBoolean(KEY_OWNED, false)))
    override val state = mutableState.asStateFlow()
    private val mutableMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    override val messages = mutableMessages.asSharedFlow()

    private val client = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()
    private val connecting = Mutex()
    private var productDetails: ProductDetails? = null
    private var refreshJob: Job? = null

    /** True while Google Play's purchase sheet is open, so a completed purchase is thanked once. */
    private var purchaseInProgress = false

    init {
        refresh()
    }

    override fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = scope.launch {
            if (connect() != BillingResponseCode.OK) return@launch
            if (productDetails == null) loadProduct()
            val (code, purchases) = queryPurchases()
            if (code == BillingResponseCode.OK) apply(purchases, announce = true)
        }
    }

    override fun purchase(activity: Activity) {
        scope.launch {
            if (state.value.owned) {
                mutableMessages.emit(SupportPurchases.ALREADY_SUPPORTER)
                return@launch
            }
            val code = connect()
            if (code != BillingResponseCode.OK) {
                reportPurchaseProblem(code)
                return@launch
            }
            val details = productDetails ?: loadProduct()
            if (details == null) {
                reportPurchaseProblem(BillingResponseCode.ITEM_UNAVAILABLE)
                return@launch
            }
            val product = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(details)
                .apply { details.oneTimePurchaseOfferDetails?.offerToken?.let(::setOfferToken) }
                .build()
            val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(product)).build()
            purchaseInProgress = true
            val result = client.launchBillingFlow(activity, params)
            if (result.responseCode != BillingResponseCode.OK) {
                purchaseInProgress = false
                reportPurchaseProblem(result.responseCode)
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        scope.launch {
            when (SupportPurchases.problem(result.responseCode)) {
                null -> apply(purchases.orEmpty(), announce = true)
                // Bought earlier, on this or another device: restore it instead of failing.
                SupportProblem.ALREADY_OWNED -> {
                    val (code, owned) = queryPurchases()
                    if (code == BillingResponseCode.OK) apply(owned, announce = false)
                    if (state.value.owned) mutableMessages.emit(SupportPurchases.RESTORED)
                }
                else -> reportPurchaseProblem(result.responseCode)
            }
            purchaseInProgress = false
        }
    }

    override fun restore() {
        scope.launch {
            val code = connect()
            if (code != BillingResponseCode.OK) {
                mutableMessages.emit(SupportPurchases.restoreFailedMessage(problemOf(code)))
                return@launch
            }
            val (queryCode, purchases) = queryPurchases()
            if (queryCode != BillingResponseCode.OK) {
                mutableMessages.emit(SupportPurchases.restoreFailedMessage(problemOf(queryCode)))
                return@launch
            }
            mutableMessages.emit(SupportPurchases.restoreMessage(apply(purchases, announce = false)))
        }
    }

    override fun close() {
        scope.cancel()
        client.endConnection()
    }

    /** Updates the state from Google Play's purchases and acknowledges new ones. */
    private suspend fun apply(purchases: List<Purchase>, announce: Boolean): SupportOwnership {
        val ownership = SupportPurchases.ownership(purchases.map(::record))
        val before = state.value
        mutableState.update { it.copy(owned = ownership.owned, pending = ownership.pending) }
        prefs.edit().putBoolean(KEY_OWNED, ownership.owned).apply()
        if (announce) {
            when {
                ownership.owned && !before.owned && (purchaseInProgress || before.pending) ->
                    mutableMessages.emit(SupportPurchases.THANK_YOU)
                ownership.pending && !before.pending && purchaseInProgress ->
                    mutableMessages.emit(SupportPurchases.PENDING)
            }
        }
        ownership.toAcknowledge.forEach { acknowledge(it) }
        return ownership
    }

    private suspend fun reportPurchaseProblem(code: Int) {
        SupportPurchases.purchaseMessage(problemOf(code))?.let { mutableMessages.emit(it) }
    }

    private fun problemOf(code: Int) = SupportPurchases.problem(code) ?: SupportProblem.UNKNOWN

    private suspend fun connect(): Int = connecting.withLock {
        if (client.isReady) return@withLock BillingResponseCode.OK
        suspendCancellableCoroutine { continuation ->
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (continuation.isActive) continuation.resume(result.responseCode)
                }

                // Automatic service reconnection handles later disconnects.
                override fun onBillingServiceDisconnected() = Unit
            })
        }
    }

    private suspend fun loadProduct(): ProductDetails? {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(SUPPORT_PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ),
            )
            .build()
        val details = suspendCancellableCoroutine { continuation ->
            client.queryProductDetailsAsync(params) { result, found ->
                val product = found.productDetailsList.firstOrNull { it.productId == SUPPORT_PRODUCT_ID }
                    .takeIf { result.responseCode == BillingResponseCode.OK }
                if (continuation.isActive) continuation.resume(product)
            }
        }
        if (details != null) {
            productDetails = details
            val price = details.oneTimePurchaseOfferDetails?.formattedPrice
                ?: details.oneTimePurchaseOfferDetailsList?.firstOrNull()?.formattedPrice
            mutableState.update { it.copy(price = price) }
        }
        return details
    }

    private suspend fun queryPurchases(): Pair<Int, List<Purchase>> {
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        return suspendCancellableCoroutine { continuation ->
            client.queryPurchasesAsync(params) { result, purchases ->
                if (continuation.isActive) continuation.resume(result.responseCode to purchases)
            }
        }
    }

    private suspend fun acknowledge(token: String) {
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build()
        // A failure is retried on the next check; the purchase stays owned meanwhile.
        suspendCancellableCoroutine { continuation ->
            client.acknowledgePurchase(params) { if (continuation.isActive) continuation.resume(Unit) }
        }
    }

    private fun record(purchase: Purchase) = PurchaseRecord(
        products = purchase.products,
        state = when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> PurchaseRecord.State.PURCHASED
            Purchase.PurchaseState.PENDING -> PurchaseRecord.State.PENDING
            else -> PurchaseRecord.State.UNSPECIFIED
        },
        acknowledged = purchase.isAcknowledged,
        token = purchase.purchaseToken,
    )

    private companion object {
        const val PREFS = "support_purchase"
        const val KEY_OWNED = "owned"
    }
}
