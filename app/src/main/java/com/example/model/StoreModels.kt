package com.example.model

import androidx.compose.runtime.Immutable

/**
 * Google Play Billing one-time non-consumable product IDs.
 * Create matching In-App Products (One-time products) in Google Play Console before publishing.
 */
enum class StoreProduct(
    val productId: String,
    val title: String,
    val subtitle: String,
    val highlights: List<String>,
    val isBundle: Boolean = false
) {
    COMPLETE_SANCTUARY(
        productId = "pack_complete_sanctuary",
        title = "Complete Sanctuary",
        subtitle = "Everything in Ripple Garden — forever",
        highlights = listOf(
            "All 60 handcrafted ponds across 5 serene chapters",
            "Resonance Bells, Swirling Eddies & Endless Garden",
            "All 3 Seasonal Themes, Koi Varieties & Soundscapes"
        ),
        isBundle = true
    ),
    FULL_GARDEN_UNLOCK(
        productId = "ripple_garden_full_unlock",
        title = "Full Garden Unlock",
        subtitle = "Unlock all 60 handcrafted ponds & Endless Garden",
        highlights = listOf(
            "Twilight (11–20), Moonlit (21–30) & Starlight Sanctuary (31–45)",
            "Whispering Lanterns Swirling Eddies (Ponds 46–60)",
            "Includes Endless Garden procedural mode"
        )
    ),
    ENDLESS_GARDEN(
        productId = "pack_endless_garden",
        title = "Endless Garden",
        subtitle = "Infinite procedural ponds for calm replayability",
        highlights = listOf(
            "Endless stream of validated procedural pond layouts",
            "Track your highest stage across synced devices",
            "Also included in Full Garden Unlock & Complete Sanctuary"
        )
    ),
    SAKURA_SPRING_PACK(
        productId = "pack_sakura_spring",
        title = "Sakura Spring Pack",
        subtitle = "Cherry blossom reflections, calico koi & rain",
        highlights = listOf(
            "Sakura Spring pond theme",
            "Imperial Calico koi fish",
            "Gentle Spring Rain soundscape"
        )
    ),
    AUTUMN_MAPLE_PACK(
        productId = "pack_autumn_maple",
        title = "Autumn Maple Pack",
        subtitle = "Warm amber twilight, monarch koi & bamboo chimes",
        highlights = listOf(
            "Autumn Maple pond theme",
            "Golden Monarch koi fish",
            "Bamboo Wind Chimes soundscape"
        )
    ),
    WINTER_LANTERNS_PACK(
        productId = "pack_winter_lanterns",
        title = "Winter Lanterns Pack",
        subtitle = "Frosted slate water, silver koi & frost harp",
        highlights = listOf(
            "Winter Lanterns pond theme",
            "Celestial Silver koi fish",
            "Frost Glass Harp soundscape"
        )
    );

    companion object {
        fun fromProductId(id: String): StoreProduct? = entries.firstOrNull { it.productId == id }
    }
}

@Immutable
data class Entitlements(
    val ownedProductIds: Set<String> = emptySet()
) {
    val hasCompleteBundle: Boolean
        get() = StoreProduct.COMPLETE_SANCTUARY.productId in ownedProductIds

    val hasFullGarden: Boolean
        get() = hasCompleteBundle || StoreProduct.FULL_GARDEN_UNLOCK.productId in ownedProductIds

    val hasEndlessGarden: Boolean
        get() = hasCompleteBundle ||
            hasFullGarden ||
            StoreProduct.ENDLESS_GARDEN.productId in ownedProductIds

    val hasSakuraPack: Boolean
        get() = hasCompleteBundle || StoreProduct.SAKURA_SPRING_PACK.productId in ownedProductIds

    val hasAutumnPack: Boolean
        get() = hasCompleteBundle || StoreProduct.AUTUMN_MAPLE_PACK.productId in ownedProductIds

    val hasWinterPack: Boolean
        get() = hasCompleteBundle || StoreProduct.WINTER_LANTERNS_PACK.productId in ownedProductIds

    fun owns(product: StoreProduct): Boolean = when (product) {
        StoreProduct.COMPLETE_SANCTUARY -> hasCompleteBundle ||
            (hasFullGarden && hasSakuraPack && hasAutumnPack && hasWinterPack)
        StoreProduct.FULL_GARDEN_UNLOCK -> hasFullGarden
        StoreProduct.ENDLESS_GARDEN -> hasEndlessGarden
        StoreProduct.SAKURA_SPRING_PACK -> hasSakuraPack
        StoreProduct.AUTUMN_MAPLE_PACK -> hasAutumnPack
        StoreProduct.WINTER_LANTERNS_PACK -> hasWinterPack
    }

    fun isLevelUnlockedByPurchase(levelId: Int): Boolean {
        // Morning Pond (Ponds 1–10) is always 100% free
        return levelId <= FREE_PUZZLE_CHAPTER_MAX_LEVEL || hasFullGarden
    }

    fun isThemeOwned(theme: PondTheme): Boolean = when (theme.requiredProduct) {
        null -> true
        else -> owns(theme.requiredProduct)
    }

    fun isKoiStyleOwned(style: KoiStyle): Boolean = when (style.requiredProduct) {
        null -> true
        else -> owns(style.requiredProduct)
    }

    fun isSoundscapeOwned(style: SoundscapeStyle): Boolean = when (style.requiredProduct) {
        null -> true
        else -> owns(style.requiredProduct)
    }

    companion object {
        const val FREE_PUZZLE_CHAPTER_MAX_LEVEL = 10
    }
}

enum class PurchaseStatus {
    PURCHASED,
    RESTORED,
    PENDING,
    REVOKED
}

@Immutable
data class VerifiedPurchaseEvent(
    val productId: String,
    val orderId: String?,
    val priceDisplay: String?,
    val status: PurchaseStatus
)

@Immutable
data class PurchaseHistoryItem(
    val id: String,
    val productId: String,
    val productTitle: String,
    val orderId: String?,
    val priceDisplay: String?,
    val status: PurchaseStatus,
    val purchasedAtMillis: Long?
)

enum class SyncStatus {
    IDLE,
    SYNCING,
    SYNCED,
    OFFLINE,
    ERROR
}

@Immutable
data class CloudAccountUiState(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val syncStatus: SyncStatus = SyncStatus.IDLE,
    val lastSyncedAtMillis: Long? = null,
    val syncError: String? = null,
    val purchaseHistory: List<PurchaseHistoryItem> = emptyList()
)

@Immutable
data class BillingUiState(
    val isPlayStoreConnected: Boolean = false,
    val isLoadingPrices: Boolean = false,
    val hasLoadedCatalog: Boolean = false,
    val localizedPrices: Map<String, String> = emptyMap(),
    val pendingProductIds: Set<String> = emptySet(),
    val statusMessage: String? = null
) {
    fun localizedPriceFor(product: StoreProduct): String? = localizedPrices[product.productId]
}
