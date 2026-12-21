package com.example.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.model.BillingUiState
import com.example.model.PurchaseStatus
import com.example.model.StoreProduct
import com.example.model.VerifiedPurchaseEvent
import com.example.security.AppIntegrityGuard
import com.example.security.SecurityIntegrityHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Hardened Google Play Billing Library 7.x manager for one-time non-consumable unlocks
 * (Full Garden Unlock, Seasonal Cosmetic & Soundscape Packs, and Complete Sanctuary Bundle).
 *
 * Security hardening:
 * - Validates purchase packageName, non-blank purchaseToken, and strict StoreProduct allowlist.
 * - Requires successful acknowledgement before persisting newly purchased items.
 * - Authoritatively reconciles active entitlements on connected Play Store queries.
 * - Sanitizes all user-facing messages so internal billing debug strings are never exposed.
 */
class PlayBillingManager(
    context: Context,
    private val scope: CoroutineScope,
    private val onPurchasesVerified: suspend (Set<String>) -> Unit,
    private val onPurchasesReconciled: suspend (Set<String>) -> Unit = onPurchasesVerified,
    private val onPurchaseEvents: suspend (List<VerifiedPurchaseEvent>) -> Unit = {}
) : PurchasesUpdatedListener {

    private val appContext: Context = context.applicationContext
    private val appPackageName: String = appContext.packageName
    private val integrityReport = AppIntegrityGuard.evaluate(appContext)

    private val _billingState = MutableStateFlow(BillingUiState())
    val billingState: StateFlow<BillingUiState> = _billingState.asStateFlow()

    private val productDetailsMap = mutableMapOf<String, ProductDetails>()

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun startConnection() {
        if (!integrityReport.isTrusted) {
            _billingState.update {
                it.copy(
                    isPlayStoreConnected = false,
                    isLoadingPrices = false,
                    statusMessage = "Please install the official Ripple Garden app from Google Play to unlock content."
                )
            }
            return
        }
        if (billingClient.isReady) {
            queryCatalogAndOwnedPurchases()
            return
        }
        _billingState.update { it.copy(isLoadingPrices = true) }
        runCatching {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        _billingState.update { it.copy(isPlayStoreConnected = true) }
                        queryCatalogAndOwnedPurchases()
                    } else {
                        _billingState.update {
                            it.copy(
                                isPlayStoreConnected = false,
                                isLoadingPrices = false,
                                statusMessage = null
                            )
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _billingState.update {
                        it.copy(
                            isPlayStoreConnected = false,
                            isLoadingPrices = false
                        )
                    }
                }
            })
        }.onFailure {
            _billingState.update {
                it.copy(
                    isPlayStoreConnected = false,
                    isLoadingPrices = false
                )
            }
        }
    }

    fun refreshPurchases() {
        if (billingClient.isReady) {
            queryOwnedPurchases(showRestoredMessage = false)
        } else {
            startConnection()
        }
    }

    fun restorePurchases() {
        if (!integrityReport.isTrusted) {
            _billingState.update {
                it.copy(
                    statusMessage = "Please install the official Ripple Garden app from Google Play to restore purchases."
                )
            }
            return
        }
        if (!billingClient.isReady) {
            _billingState.update {
                it.copy(
                    statusMessage = "Google Play isn't available right now. Connect to the internet with Google Play to restore purchases."
                )
            }
            startConnection()
            return
        }
        queryOwnedPurchases(showRestoredMessage = true)
    }

    fun clearStatusMessage() {
        _billingState.update { it.copy(statusMessage = null) }
    }

    fun launchPurchase(activity: Activity, product: StoreProduct) {
        if (!integrityReport.isTrusted) {
            _billingState.update {
                it.copy(
                    statusMessage = "Please install the official Ripple Garden app from Google Play to complete purchases."
                )
            }
            return
        }
        if (!billingClient.isReady) {
            _billingState.update {
                it.copy(
                    statusMessage = "Google Play isn't connected right now. Please check your connection and try again."
                )
            }
            startConnection()
            return
        }

        val details = productDetailsMap[product.productId]
        if (details == null) {
            _billingState.update {
                it.copy(
                    statusMessage = "Pricing is still loading from Google Play. Please try again in a moment."
                )
            }
            queryProductDetails()
            return
        }

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()

        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _billingState.update {
                it.copy(statusMessage = "Unable to open Google Play checkout right now. Please try again.")
            }
        }
    }

    private fun queryCatalogAndOwnedPurchases() {
        queryProductDetails()
        queryOwnedPurchases(showRestoredMessage = false)
    }

    private fun queryProductDetails() {
        _billingState.update { it.copy(isLoadingPrices = true) }
        val productList = StoreProduct.entries.map { product ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(product.productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val priceMap = mutableMapOf<String, String>()
                detailsList.forEach { details ->
                    if (SecurityIntegrityHelper.isValidProductId(details.productId)) {
                        productDetailsMap[details.productId] = details
                        val formatted = details.oneTimePurchaseOfferDetails?.formattedPrice
                        if (!formatted.isNullOrBlank()) {
                            priceMap[details.productId] = formatted
                        }
                    }
                }
                _billingState.update {
                    it.copy(
                        localizedPrices = priceMap,
                        isLoadingPrices = false,
                        hasLoadedCatalog = true
                    )
                }
            } else {
                _billingState.update {
                    it.copy(isLoadingPrices = false)
                }
            }
        }
    }

    private fun queryOwnedPurchases(showRestoredMessage: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                handlePurchaseList(
                    purchases = purchases,
                    showRestoredMessage = showRestoredMessage,
                    isAuthoritativeQuery = true
                )
            } else if (showRestoredMessage) {
                _billingState.update {
                    it.copy(statusMessage = "Couldn't reach Google Play right now. Please try again later.")
                }
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (!purchases.isNullOrEmpty()) {
                    handlePurchaseList(
                        purchases = purchases,
                        showRestoredMessage = false,
                        isAuthoritativeQuery = false
                    )
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _billingState.update { it.copy(statusMessage = null) }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                queryOwnedPurchases(showRestoredMessage = true)
            }
            else -> {
                _billingState.update {
                    it.copy(statusMessage = "Purchase didn't complete. No charge was made.")
                }
            }
        }
    }

    private fun isStructurallyValidPurchase(purchase: Purchase): Boolean {
        if (!integrityReport.isTrusted) {
            return false
        }
        if (!SecurityIntegrityHelper.verifyPackageIdentity(appPackageName)) {
            return false
        }
        if (purchase.packageName.isNotBlank() && purchase.packageName != appPackageName) {
            return false
        }
        if (purchase.purchaseToken.isBlank()) {
            return false
        }
        return true
    }

    private fun handlePurchaseList(
        purchases: List<Purchase>,
        showRestoredMessage: Boolean,
        isAuthoritativeQuery: Boolean
    ) {
        val acknowledgedIds = mutableSetOf<String>()
        val pendingIds = mutableSetOf<String>()
        val auditEvents = mutableListOf<VerifiedPurchaseEvent>()
        val unacknowledgedPurchases = mutableListOf<Pair<Purchase, Set<String>>>()

        for (purchase in purchases) {
            if (!isStructurallyValidPurchase(purchase)) continue
            val validProducts = SecurityIntegrityHelper.sanitizeProductIds(purchase.products.toSet())
            if (validProducts.isEmpty()) continue
            val safeOrderId = purchase.orderId?.takeIf { it.isNotBlank() }

            when (purchase.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> {
                    if (purchase.isAcknowledged) {
                        acknowledgedIds.addAll(validProducts)
                        val status = if (showRestoredMessage || isAuthoritativeQuery) {
                            PurchaseStatus.RESTORED
                        } else {
                            PurchaseStatus.PURCHASED
                        }
                        validProducts.forEach { pid ->
                            auditEvents.add(
                                VerifiedPurchaseEvent(
                                    productId = pid,
                                    orderId = safeOrderId,
                                    priceDisplay = _billingState.value.localizedPrices[pid],
                                    status = status
                                )
                            )
                        }
                    } else {
                        unacknowledgedPurchases.add(purchase to validProducts)
                    }
                }
                Purchase.PurchaseState.PENDING -> {
                    pendingIds.addAll(validProducts)
                    validProducts.forEach { pid ->
                        auditEvents.add(
                            VerifiedPurchaseEvent(
                                productId = pid,
                                orderId = safeOrderId,
                                priceDisplay = _billingState.value.localizedPrices[pid],
                                status = PurchaseStatus.PENDING
                            )
                        )
                    }
                }
                else -> Unit
            }
        }

        // Acknowledge any newly purchased items and grant only after Play confirms acknowledgement
        for ((purchase, validProducts) in unacknowledgedPurchases) {
            val safeOrderId = purchase.orderId?.takeIf { it.isNotBlank() }
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.acknowledgePurchase(ackParams) { ackResult ->
                if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    val ackEvents = validProducts.map { pid ->
                        VerifiedPurchaseEvent(
                            productId = pid,
                            orderId = safeOrderId,
                            priceDisplay = _billingState.value.localizedPrices[pid],
                            status = PurchaseStatus.PURCHASED
                        )
                    }
                    scope.launch {
                        onPurchasesVerified(validProducts)
                        onPurchaseEvents(ackEvents)
                    }
                    _billingState.update {
                        it.copy(statusMessage = "Thank you for supporting Ripple Garden!")
                    }
                }
            }
        }

        val hasAnyActive = acknowledgedIds.isNotEmpty() || unacknowledgedPurchases.isNotEmpty()
        _billingState.update { state ->
            val msg = when {
                pendingIds.isNotEmpty() -> "Your purchase is pending confirmation from Google Play and will unlock automatically once complete."
                showRestoredMessage && hasAnyActive -> "Purchases restored. Welcome back to your garden!"
                showRestoredMessage -> "No previous Google Play purchases were found for this account."
                !isAuthoritativeQuery && acknowledgedIds.isNotEmpty() -> "Thank you for supporting Ripple Garden!"
                else -> state.statusMessage
            }
            state.copy(
                pendingProductIds = pendingIds,
                statusMessage = msg
            )
        }

        if (isAuthoritativeQuery) {
            // Reconcile only if there are no in-flight acknowledgements that would race with reconciliation
            if (unacknowledgedPurchases.isEmpty()) {
                scope.launch {
                    onPurchasesReconciled(acknowledgedIds)
                    if (auditEvents.isNotEmpty()) onPurchaseEvents(auditEvents)
                }
            } else if (acknowledgedIds.isNotEmpty()) {
                scope.launch {
                    onPurchasesVerified(acknowledgedIds)
                    if (auditEvents.isNotEmpty()) onPurchaseEvents(auditEvents)
                }
            }
        } else if (acknowledgedIds.isNotEmpty()) {
            scope.launch {
                onPurchasesVerified(acknowledgedIds)
                if (auditEvents.isNotEmpty()) onPurchaseEvents(auditEvents)
            }
        } else if (auditEvents.isNotEmpty()) {
            scope.launch {
                onPurchaseEvents(auditEvents)
            }
        }
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
    }
}
