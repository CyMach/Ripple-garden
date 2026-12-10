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
import com.example.model.StoreProduct
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Google Play Billing Library 7.x manager for one-time non-consumable unlocks
 * (Full Garden Unlock, Seasonal Cosmetic & Soundscape Packs, and Complete Sanctuary Bundle).
 */
class PlayBillingManager(
    context: Context,
    private val scope: CoroutineScope,
    private val onPurchasesVerified: suspend (Set<String>) -> Unit
) : PurchasesUpdatedListener {

    private val _billingState = MutableStateFlow(BillingUiState())
    val billingState: StateFlow<BillingUiState> = _billingState.asStateFlow()

    private val productDetailsMap = mutableMapOf<String, ProductDetails>()

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            queryCatalogAndOwnedPurchases()
            return
        }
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
                                statusMessage = null
                            )
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _billingState.update { it.copy(isPlayStoreConnected = false) }
                }
            })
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
        if (!billingClient.isReady) {
            _billingState.update {
                it.copy(
                    statusMessage = "Google Play Billing is unavailable on this sideloaded build. Install via Google Play to restore purchases."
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
        if (!billingClient.isReady) {
            _billingState.update {
                it.copy(
                    statusMessage = "Google Play Billing isn't connected on this device. Install via Google Play Testing to complete purchases."
                )
            }
            startConnection()
            return
        }

        val details = productDetailsMap[product.productId]
        if (details == null) {
            _billingState.update {
                it.copy(
                    statusMessage = "Product \"${product.productId}\" isn't active in Google Play Console yet. Create matching one-time products in Play Console to test live checkout."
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
                it.copy(statusMessage = "Unable to open Google Play checkout (${result.debugMessage.ifBlank { "code ${result.responseCode}" }}).")
            }
        }
    }

    private fun queryCatalogAndOwnedPurchases() {
        queryProductDetails()
        queryOwnedPurchases(showRestoredMessage = false)
    }

    private fun queryProductDetails() {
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
                    productDetailsMap[details.productId] = details
                    val formatted = details.oneTimePurchaseOfferDetails?.formattedPrice
                    if (!formatted.isNullOrBlank()) {
                        priceMap[details.productId] = formatted
                    }
                }
                _billingState.update { it.copy(localizedPrices = priceMap) }
            }
        }
    }

    private fun queryOwnedPurchases(showRestoredMessage: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                handlePurchaseList(purchases, showRestoredMessage)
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
                    handlePurchaseList(purchases, showRestoredMessage = false)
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

    private fun handlePurchaseList(purchases: List<Purchase>, showRestoredMessage: Boolean) {
        val verifiedIds = mutableSetOf<String>()
        val pendingIds = mutableSetOf<String>()

        for (purchase in purchases) {
            when (purchase.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> {
                    verifiedIds.addAll(purchase.products)
                    if (!purchase.isAcknowledged) {
                        val ackParams = AcknowledgePurchaseParams.newBuilder()
                            .setPurchaseToken(purchase.purchaseToken)
                            .build()
                        billingClient.acknowledgePurchase(ackParams) { /* acknowledged */ }
                    }
                }
                Purchase.PurchaseState.PENDING -> {
                    pendingIds.addAll(purchase.products)
                }
                else -> Unit
            }
        }

        _billingState.update { state ->
            val msg = when {
                pendingIds.isNotEmpty() -> "Your purchase is pending confirmation from Google Play and will unlock automatically once complete."
                showRestoredMessage && verifiedIds.isNotEmpty() -> "Purchases restored. Welcome back to your garden!"
                showRestoredMessage -> "No previous Google Play purchases were found for this account."
                verifiedIds.isNotEmpty() -> "Thank you for supporting Ripple Garden!"
                else -> state.statusMessage
            }
            state.copy(
                pendingProductIds = pendingIds,
                statusMessage = msg
            )
        }

        if (verifiedIds.isNotEmpty()) {
            scope.launch {
                onPurchasesVerified(verifiedIds)
            }
        }
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
    }
}
