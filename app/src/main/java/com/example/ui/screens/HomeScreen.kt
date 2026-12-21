package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.PondSimulation
import com.example.model.AudioMode
import com.example.model.GameWorld
import com.example.ui.canvas.PondCanvas
import com.example.ui.theme.LocalWorldStyle
import com.example.ui.theme.worldStyleFor
import com.example.viewmodel.RippleGardenUiState

@Composable
fun HomeScreen(
    uiState: RippleGardenUiState,
    simulation: PondSimulation,
    frameTickProvider: () -> Long,
    audioPulseProvider: () -> Float = { 0f },
    onPondTap: (Float, Float, Float) -> Unit,
    onPondSkim: (Float, Float) -> Unit,
    onContinue: () -> Unit,
    onOpenDailyPond: () -> Unit,
    onOpenPuzzleGarden: () -> Unit,
    onOpenFreePond: () -> Unit,
    onOpenMultiplayer: () -> Unit = {},
    onOpenEndlessGarden: () -> Unit,
    onOpenStore: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenSoundSanctuary: () -> Unit = {},
    onCycleTheme: () -> Unit,
    onSelectWorld: (GameWorld) -> Unit = {},
    onOpenWorldsHub: () -> Unit = {}
) {
    val world = uiState.settings.gameWorld
    val style = LocalWorldStyle.current
    val copy = style.copy

    Box(modifier = Modifier.fillMaxSize()) {
        // Live interactive animated world backdrop (same ripple physics!)
        PondCanvas(
            simulation = simulation,
            frameTickProvider = frameTickProvider,
            audioPulseProvider = audioPulseProvider,
            gameWorld = world,
            theme = uiState.activeTheme,
            flowerStyle = uiState.settings.flowerStyle,
            particleStyle = uiState.settings.particleStyle,
            koiStyle = uiState.settings.koiStyle,
            reducedMotion = uiState.settings.reducedMotion,
            highContrast = uiState.settings.highContrast,
            enableChargeRipple = true,
            onPondTap = onPondTap,
            onPondSkim = onPondSkim,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle vertical veil so typography stays crisp while letting the live canvas shine
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x66050B14),
                            Color(0x1E050B14),
                            Color(0x88040912)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Reward count + Sound + Worlds Gallery / Atmosphere pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenJournal,
                    shape = CircleShape,
                    color = style.cardSurface,
                    border = BorderStroke(1.dp, style.highlightAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("home_journal_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = style.rewardIcon,
                            contentDescription = "Open ${copy.journalTitle}",
                            tint = style.highlightAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${uiState.progress.totalPetals} / 180",
                            style = MaterialTheme.typography.labelLarge,
                            color = style.textPrimary
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isSilent = uiState.settings.audioMode == AudioMode.SILENT
                    Surface(
                        onClick = onOpenSoundSanctuary,
                        shape = CircleShape,
                        color = style.cardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isSilent) style.cardBorder else style.primaryAccent.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_sound_sanctuary_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSilent) Icons.Rounded.MusicOff else Icons.Rounded.MusicNote,
                                contentDescription = stringResource(R.string.btn_sound_sanctuary),
                                tint = if (isSilent) style.textMuted else style.primaryAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    if (!GameWorld.ENABLE_EXTRA_WORLDS || !world.isArcadeWorld) {
                        Surface(
                            onClick = onCycleTheme,
                            shape = CircleShape,
                            color = style.cardSurface,
                            border = BorderStroke(1.dp, style.cardBorder),
                            modifier = Modifier.testTag("home_theme_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = "Switch pond atmosphere",
                                    tint = style.primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = uiState.activeTheme.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = style.textPrimary
                                )
                            }
                        }
                    } else {
                        Surface(
                            onClick = onOpenWorldsHub,
                            shape = CircleShape,
                            color = style.cardSurface,
                            border = BorderStroke(1.dp, style.highlightAccent.copy(alpha = 0.65f)),
                            modifier = Modifier.testTag("home_worlds_pill_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = "Open Arcade Worlds",
                                    tint = style.highlightAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Worlds",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = style.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Hero World Emblem + Dynamic Title & Tagline
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(style.highlightAccent.copy(alpha = 0.36f), Color.Transparent)
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = style.emblemIcon,
                    contentDescription = null,
                    tint = style.highlightAccent,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = world.gameTitle,
                style = MaterialTheme.typography.displayLarge,
                color = style.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = world.tagline,
                style = MaterialTheme.typography.bodyLarge,
                color = style.textMuted,
                textAlign = TextAlign.Center
            )

            if (GameWorld.ENABLE_EXTRA_WORLDS) {
                Spacer(modifier = Modifier.height(18.dp))

                // 1-Tap Game World & Theme Switcher Strip (hidden until v1.1)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CHOOSE YOUR GAME WORLD",
                            style = MaterialTheme.typography.labelMedium,
                            color = style.highlightAccent
                        )
                        Surface(
                            onClick = onOpenWorldsHub,
                            shape = CircleShape,
                            color = style.cardSurface.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, style.cardBorder),
                            modifier = Modifier.testTag("home_explore_worlds_button")
                        ) {
                            Text(
                                text = "All 5 Worlds",
                                style = MaterialTheme.typography.labelMedium,
                                color = style.primaryAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GameWorld.entries.forEach { candidate ->
                            WorldQuickChip(
                                world = candidate,
                                selected = candidate == world,
                                onClick = { onSelectWorld(candidate) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f, fill = true))
            Spacer(modifier = Modifier.height(22.dp))

            // Centered thumb-reachable gameplay controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                val continueLabel = if (uiState.progress.completedLevels.isEmpty()) {
                    "Play ${copy.unitLabel} 1"
                } else {
                    "Continue  •  ${copy.unitLabel} ${uiState.progress.currentLevel}"
                }

                Button(
                    onClick = onContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("home_continue_button"),
                    shape = RoundedCornerShape(style.buttonRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = style.ctaContainer,
                        contentColor = style.ctaContent
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = continueLabel,
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                val dailyDoneToday = uiState.progress.lastCompletedDailyKey == uiState.todayDailyKey
                val streakSuffix = if (uiState.progress.dailyStreak > 1) {
                    " • ${uiState.progress.dailyStreak}-day streak"
                } else {
                    ""
                }
                HomeModeCard(
                    title = if (dailyDoneToday) copy.dailyModeDoneTitle else copy.dailyModeTitle,
                    subtitle = when {
                        dailyDoneToday -> "Today's challenge complete$streakSuffix • ${uiState.progress.totalDailyBlooms} total"
                        uiState.progress.totalDailyBlooms > 0 -> "Fresh daily challenge$streakSuffix • ${uiState.progress.totalDailyBlooms} won"
                        else -> copy.dailyModeSubtitle
                    },
                    icon = Icons.Rounded.WbSunny,
                    accent = style.highlightAccent,
                    testTag = "home_daily_pond_button",
                    onClick = onOpenDailyPond
                )

                HomeModeCard(
                    title = copy.puzzleModeTitle,
                    subtitle = "${uiState.progress.completedLevels.size} of 60 ${copy.unitPlural} cleared",
                    icon = Icons.Rounded.GridView,
                    accent = style.secondaryAccent,
                    testTag = "home_puzzle_garden_button",
                    onClick = onOpenPuzzleGarden
                )

                HomeModeCard(
                    title = copy.freeModeTitle,
                    subtitle = copy.freeModeSubtitle,
                    icon = Icons.Rounded.WaterDrop,
                    accent = style.primaryAccent,
                    testTag = "home_free_pond_button",
                    onClick = onOpenFreePond
                )

                HomeModeCard(
                    title = stringResource(R.string.btn_multiplayer),
                    subtitle = stringResource(
                        R.string.mp_home_subtitle_format,
                        uiState.multiplayer.maxPlayersForWorld
                    ),
                    icon = Icons.Rounded.Groups,
                    accent = style.primaryAccent,
                    testTag = "home_multiplayer_button",
                    onClick = onOpenMultiplayer
                )

                val endlessUnlocked = uiState.entitlements.hasEndlessGarden
                val endlessPrice = uiState.billing.localizedPriceFor(com.example.model.StoreProduct.ENDLESS_GARDEN)
                HomeModeCard(
                    title = copy.endlessModeTitle,
                    subtitle = when {
                        !endlessUnlocked && endlessPrice != null -> "$endlessPrice • Included in bundles"
                        !endlessUnlocked -> "Unlock to play • Included in bundles"
                        uiState.progress.highestEndlessStage > 0 -> "Highest stage: ${uiState.progress.highestEndlessStage}"
                        else -> copy.endlessModeSubtitle
                    },
                    icon = if (endlessUnlocked) Icons.Rounded.AllInclusive else Icons.Rounded.Lock,
                    accent = style.highlightAccent,
                    testTag = "home_endless_garden_button",
                    onClick = onOpenEndlessGarden
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onOpenStore,
                        shape = RoundedCornerShape(style.buttonRadius),
                        color = style.cardSurface.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, style.highlightAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("home_store_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Spa,
                                contentDescription = null,
                                tint = style.highlightAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (world.isArcadeWorld) "Unlock 60" else "Sanctuary",
                                style = MaterialTheme.typography.labelLarge,
                                color = style.textPrimary
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(style.buttonRadius),
                        color = style.cardSurface.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, style.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("home_settings_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = style.textMuted,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.btn_settings),
                                style = MaterialTheme.typography.labelLarge,
                                color = style.textPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun WorldQuickChip(
    world: GameWorld,
    selected: Boolean,
    onClick: () -> Unit
) {
    val itemStyle = remember(world) { worldStyleFor(world) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = itemStyle.cardSurface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) itemStyle.highlightAccent else itemStyle.cardBorder
        ),
        modifier = Modifier
            .width(126.dp)
            .height(82.dp)
            .testTag("home_world_chip_${world.name.lowercase()}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = itemStyle.bannerRes),
                contentDescription = world.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x28000000),
                                Color(0xCC060C18)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = itemStyle.emblemIcon,
                        contentDescription = null,
                        tint = itemStyle.highlightAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = world.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (selected) "Active" else world.badgeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) itemStyle.highlightAccent else Color(0xCCF0F6FF),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HomeModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val style = LocalWorldStyle.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(style.cardRadius),
        color = style.cardSurface,
        border = BorderStroke(1.dp, style.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(accent.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = style.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = style.textMuted
                )
            }
        }
    }
}
