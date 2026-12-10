package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.PondSimulation
import com.example.model.AudioMode
import com.example.ui.canvas.PondCanvas
import com.example.ui.theme.MutedMistText
import com.example.ui.theme.PaleCyanGlow
import com.example.ui.theme.PondCardBorder
import com.example.ui.theme.PondCardSurface
import com.example.ui.theme.SoftLotusPink
import com.example.ui.theme.SoftMistText
import com.example.ui.theme.WarmGoldAccent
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
    onOpenEndlessGarden: () -> Unit,
    onOpenStore: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenSoundSanctuary: () -> Unit = {},
    onCycleTheme: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Live interactive animated pond fills the entire backdrop
        PondCanvas(
            simulation = simulation,
            frameTickProvider = frameTickProvider,
            audioPulseProvider = audioPulseProvider,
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

        // Subtle vertical veil so typography stays effortlessly legible while letting the pond shine
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x5207141C),
                            Color(0x1A07141C),
                            Color(0x70061118)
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
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top quiet status bar: total petals + quick theme pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenJournal,
                    shape = CircleShape,
                    color = PondCardSurface,
                    border = BorderStroke(1.dp, WarmGoldAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("home_journal_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFlorist,
                            contentDescription = "Open Garden Journal",
                            tint = WarmGoldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${uiState.progress.totalPetals} / 180",
                            style = MaterialTheme.typography.labelLarge,
                            color = SoftMistText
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
                        color = PondCardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isSilent) PondCardBorder else PaleCyanGlow.copy(alpha = 0.42f)
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_sound_sanctuary_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSilent) Icons.Rounded.MusicOff else Icons.Rounded.MusicNote,
                                contentDescription = stringResource(R.string.btn_sound_sanctuary),
                                tint = if (isSilent) MutedMistText else PaleCyanGlow,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = onCycleTheme,
                        shape = CircleShape,
                        color = PondCardSurface,
                        border = BorderStroke(1.dp, PondCardBorder),
                        modifier = Modifier.testTag("home_theme_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "Switch pond atmosphere",
                                tint = PaleCyanGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = uiState.activeTheme.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = SoftMistText
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(38.dp))

            // Atmospheric serif title with glowing lotus emblem
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(SoftLotusPink.copy(alpha = 0.28f), Color.Transparent)
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFlorist,
                    contentDescription = null,
                    tint = SoftLotusPink.copy(alpha = 0.92f),
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayLarge,
                color = SoftMistText,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = MutedMistText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.weight(1f, fill = true))
            Spacer(modifier = Modifier.height(32.dp))

            // Centered thumb-reachable controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Primary CTA: Continue
                val continueLabel = if (uiState.progress.completedLevels.isEmpty()) {
                    "Begin Pond 1"
                } else {
                    "Continue  •  Pond ${uiState.progress.currentLevel}"
                }

                Button(
                    onClick = onContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("home_continue_button"),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PaleCyanGlow.copy(alpha = 0.90f),
                        contentColor = Color(0xFF0A242B)
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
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
                    title = if (dailyDoneToday) "Daily Pond  •  Bloomed" else "Daily Pond",
                    subtitle = when {
                        dailyDoneToday -> "Today's ritual complete$streakSuffix • ${uiState.progress.totalDailyBlooms} total"
                        uiState.progress.totalDailyBlooms > 0 -> "Fresh chime pond today$streakSuffix • ${uiState.progress.totalDailyBlooms} bloomed"
                        else -> "A fresh free pond with lotus bells every day"
                    },
                    icon = Icons.Rounded.WbSunny,
                    accent = WarmGoldAccent,
                    testTag = "home_daily_pond_button",
                    onClick = onOpenDailyPond
                )

                HomeModeCard(
                    title = stringResource(R.string.btn_puzzle_garden),
                    subtitle = "${uiState.progress.completedLevels.size} of 60 ponds bloomed",
                    icon = Icons.Rounded.GridView,
                    accent = SoftLotusPink,
                    testTag = "home_puzzle_garden_button",
                    onClick = onOpenPuzzleGarden
                )

                HomeModeCard(
                    title = stringResource(R.string.btn_free_pond),
                    subtitle = "Open sandbox • ripples, seeds & calm",
                    icon = Icons.Rounded.WaterDrop,
                    accent = PaleCyanGlow,
                    testTag = "home_free_pond_button",
                    onClick = onOpenFreePond
                )

                val endlessUnlocked = uiState.entitlements.hasFullGarden
                HomeModeCard(
                    title = stringResource(R.string.btn_endless_garden),
                    subtitle = when {
                        !endlessUnlocked -> "Included in Full Garden Unlock"
                        uiState.progress.highestEndlessStage > 0 -> "Highest stage: ${uiState.progress.highestEndlessStage}"
                        else -> "Infinite gently shifting ponds"
                    },
                    icon = if (endlessUnlocked) Icons.Rounded.AllInclusive else Icons.Rounded.Lock,
                    accent = WarmGoldAccent,
                    testTag = "home_endless_garden_button",
                    onClick = onOpenEndlessGarden
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onOpenStore,
                        shape = RoundedCornerShape(20.dp),
                        color = PondCardSurface.copy(alpha = 0.76f),
                        border = BorderStroke(1.dp, WarmGoldAccent.copy(alpha = 0.42f)),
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
                                tint = WarmGoldAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sanctuary",
                                style = MaterialTheme.typography.labelLarge,
                                color = SoftMistText
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(20.dp),
                        color = PondCardSurface.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, PondCardBorder),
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
                                tint = MutedMistText,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.btn_settings),
                                style = MaterialTheme.typography.labelLarge,
                                color = SoftMistText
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
private fun HomeModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = PondCardSurface,
        border = BorderStroke(1.dp, PondCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(accent.copy(alpha = 0.16f), CircleShape),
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
                    color = SoftMistText
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedMistText
                )
            }
        }
    }
}
