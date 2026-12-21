package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PondTheme
import com.example.model.StoreProduct
import com.example.ui.theme.MutedMistText
import com.example.ui.theme.PaleCyanGlow
import com.example.ui.theme.PondCardBorder
import com.example.ui.theme.PondCardSurface
import com.example.ui.theme.SoftLotusPink
import com.example.ui.theme.SoftMistText
import com.example.ui.theme.WarmGoldAccent
import com.example.ui.theme.pondPaletteFor
import com.example.viewmodel.RippleGardenUiState

@Composable
fun SanctuaryStoreScreen(
    uiState: RippleGardenUiState,
    onBack: () -> Unit,
    onPurchase: (StoreProduct) -> Unit,
    onRestorePurchases: () -> Unit,
    onDismissMessage: () -> Unit
) {
    BackHandler(onBack = onBack)

    val entitlements = uiState.entitlements
    val billing = uiState.billing

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A3444), Color(0xFF0E202C), Color(0xFF07131B))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = PondCardSurface,
                    border = BorderStroke(1.dp, PondCardBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("store_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.btn_back),
                            tint = SoftMistText
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = "Sanctuary",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SoftMistText
                    )
                    Text(
                        text = "One-time unlocks • No ads, no subscriptions",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedMistText
                    )
                }
            }

            // Subtle Play Store connection banner when offline or unavailable
            AnimatedVisibility(visible = !billing.isPlayStoreConnected && !billing.isLoadingPrices && billing.localizedPrices.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PondCardSurface.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, PondCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .testTag("store_offline_banner")
                ) {
                    Text(
                        text = stringResource(R.string.store_play_offline_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedMistText,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Quiet billing status notice (if present)
            AnimatedVisibility(visible = !billing.statusMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PondCardSurface,
                    border = BorderStroke(1.dp, WarmGoldAccent.copy(alpha = 0.48f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = billing.statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftMistText,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissMessage) {
                            Text("OK", color = PaleCyanGlow)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Complete Sanctuary Bundle (Hero card)
                item {
                    StoreProductCard(
                        product = StoreProduct.COMPLETE_SANCTUARY,
                        localizedPrice = billing.localizedPriceFor(StoreProduct.COMPLETE_SANCTUARY),
                        isLoadingPrice = billing.isLoadingPrices,
                        owned = entitlements.owns(StoreProduct.COMPLETE_SANCTUARY),
                        pending = StoreProduct.COMPLETE_SANCTUARY.productId in billing.pendingProductIds,
                        badge = "BEST VALUE  •  SAVE 33%",
                        accentColor = WarmGoldAccent,
                        previewTheme = null,
                        onPurchase = { onPurchase(StoreProduct.COMPLETE_SANCTUARY) }
                    )
                }

                // 2. Full Garden Unlock (Model #1)
                item {
                    Text(
                        text = "Chapters & Endless Mode",
                        style = MaterialTheme.typography.headlineSmall,
                        color = SoftMistText,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                item {
                    StoreProductCard(
                        product = StoreProduct.FULL_GARDEN_UNLOCK,
                        localizedPrice = billing.localizedPriceFor(StoreProduct.FULL_GARDEN_UNLOCK),
                        isLoadingPrice = billing.isLoadingPrices,
                        owned = entitlements.owns(StoreProduct.FULL_GARDEN_UNLOCK),
                        pending = StoreProduct.FULL_GARDEN_UNLOCK.productId in billing.pendingProductIds,
                        badge = "ONE-TIME UNLOCK",
                        accentColor = PaleCyanGlow,
                        previewTheme = PondTheme.MOONLIT,
                        onPurchase = { onPurchase(StoreProduct.FULL_GARDEN_UNLOCK) }
                    )
                }
                item {
                    StoreProductCard(
                        product = StoreProduct.ENDLESS_GARDEN,
                        localizedPrice = billing.localizedPriceFor(StoreProduct.ENDLESS_GARDEN),
                        isLoadingPrice = billing.isLoadingPrices,
                        owned = entitlements.owns(StoreProduct.ENDLESS_GARDEN),
                        pending = StoreProduct.ENDLESS_GARDEN.productId in billing.pendingProductIds,
                        badge = "STANDALONE MODE",
                        accentColor = PaleCyanGlow,
                        previewTheme = PondTheme.TWILIGHT,
                        onPurchase = { onPurchase(StoreProduct.ENDLESS_GARDEN) }
                    )
                }

                // 3. Seasonal Cosmetic & Soundscape Packs (Model #2)
                item {
                    Text(
                        text = "Seasonal Atmosphere & Soundscape Packs",
                        style = MaterialTheme.typography.headlineSmall,
                        color = SoftMistText,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                item {
                    StoreProductCard(
                        product = StoreProduct.SAKURA_SPRING_PACK,
                        localizedPrice = billing.localizedPriceFor(StoreProduct.SAKURA_SPRING_PACK),
                        isLoadingPrice = billing.isLoadingPrices,
                        owned = entitlements.owns(StoreProduct.SAKURA_SPRING_PACK),
                        pending = StoreProduct.SAKURA_SPRING_PACK.productId in billing.pendingProductIds,
                        badge = "SPRING COSMETIC PACK",
                        accentColor = SoftLotusPink,
                        previewTheme = PondTheme.SAKURA_SPRING,
                        onPurchase = { onPurchase(StoreProduct.SAKURA_SPRING_PACK) }
                    )
                }
                item {
                    StoreProductCard(
                        product = StoreProduct.AUTUMN_MAPLE_PACK,
                        localizedPrice = billing.localizedPriceFor(StoreProduct.AUTUMN_MAPLE_PACK),
                        isLoadingPrice = billing.isLoadingPrices,
                        owned = entitlements.owns(StoreProduct.AUTUMN_MAPLE_PACK),
                        pending = StoreProduct.AUTUMN_MAPLE_PACK.productId in billing.pendingProductIds,
                        badge = "AUTUMN COSMETIC PACK",
                        accentColor = WarmGoldAccent,
                        previewTheme = PondTheme.AUTUMN_MAPLE,
                        onPurchase = { onPurchase(StoreProduct.AUTUMN_MAPLE_PACK) }
                    )
                }
                item {
                    StoreProductCard(
                        product = StoreProduct.WINTER_LANTERNS_PACK,
                        localizedPrice = billing.localizedPriceFor(StoreProduct.WINTER_LANTERNS_PACK),
                        isLoadingPrice = billing.isLoadingPrices,
                        owned = entitlements.owns(StoreProduct.WINTER_LANTERNS_PACK),
                        pending = StoreProduct.WINTER_LANTERNS_PACK.productId in billing.pendingProductIds,
                        badge = "WINTER COSMETIC PACK",
                        accentColor = PaleCyanGlow,
                        previewTheme = PondTheme.WINTER_LANTERNS,
                        onPurchase = { onPurchase(StoreProduct.WINTER_LANTERNS_PACK) }
                    )
                }

                // Restore Purchases footer
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OutlinedButton(
                            onClick = onRestorePurchases,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, PondCardBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("store_restore_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = PaleCyanGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Restore Purchases", color = SoftMistText)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (uiState.account.email.isNotBlank()) {
                            Text(
                                text = "Synced to ${uiState.account.email}",
                                style = MaterialTheme.typography.labelMedium,
                                color = PaleCyanGlow.copy(alpha = 0.88f),
                                modifier = Modifier
                                    .padding(bottom = 4.dp)
                                    .testTag("store_synced_account_email")
                            )
                        }
                        Text(
                            text = "Morning Pond (Ponds 1–10) & Free Pond are always free. Verified purchases sync to your Google account and work offline.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedMistText,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreProductCard(
    product: StoreProduct,
    localizedPrice: String?,
    isLoadingPrice: Boolean,
    owned: Boolean,
    pending: Boolean,
    badge: String,
    accentColor: Color,
    previewTheme: PondTheme?,
    onPurchase: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = if (product.isBundle) Color(0xD8152F3E) else PondCardSurface.copy(alpha = 0.84f),
        border = BorderStroke(
            width = if (product.isBundle || owned) 1.5.dp else 1.dp,
            color = if (owned) PaleCyanGlow.copy(alpha = 0.65f) else accentColor.copy(alpha = if (product.isBundle) 0.60f else 0.32f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_card_${product.productId}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                // Live visual pond atmosphere preview swatch
                if (previewTheme != null) {
                    val palette = pondPaletteFor(previewTheme)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy((-6).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(listOf(palette.waterTop, palette.waterDeep))
                                )
                        )
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(palette.glowPlantCore)
                        )
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(palette.leafTints.first())
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = WarmGoldAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = product.title,
                style = MaterialTheme.typography.headlineSmall,
                color = SoftMistText
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = product.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedMistText
            )

            Spacer(modifier = Modifier.height(12.dp))

            product.highlights.forEach { bullet ->
                Row(
                    modifier = Modifier.padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFlorist,
                        contentDescription = null,
                        tint = accentColor.copy(alpha = 0.85f),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = bullet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftMistText.copy(alpha = 0.92f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (owned) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PaleCyanGlow.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, PaleCyanGlow.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Owned",
                            tint = PaleCyanGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Unlocked in Your Garden",
                            style = MaterialTheme.typography.labelLarge,
                            color = SoftMistText
                        )
                    }
                }
            } else {
                val buttonLabel = when {
                    pending -> stringResource(R.string.store_pending_confirmation)
                    localizedPrice != null -> stringResource(R.string.store_unlock_with_price, localizedPrice)
                    isLoadingPrice -> stringResource(R.string.store_loading_price)
                    else -> stringResource(R.string.store_check_availability)
                }
                val isPriceReady = localizedPrice != null
                Button(
                    onClick = onPurchase,
                    enabled = !pending && !isLoadingPrice,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when {
                            !isPriceReady -> PondCardSurface
                            product.isBundle -> WarmGoldAccent
                            else -> accentColor.copy(alpha = 0.90f)
                        },
                        contentColor = if (isPriceReady) Color(0xFF0A2029) else SoftMistText,
                        disabledContainerColor = PondCardSurface.copy(alpha = 0.65f),
                        disabledContentColor = MutedMistText
                    ),
                    border = if (!isPriceReady) BorderStroke(1.dp, PondCardBorder) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("buy_button_${product.productId}")
                ) {
                    Text(
                        text = buttonLabel,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}
