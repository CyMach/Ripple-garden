package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Cyclone
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.PondSimulation
import com.example.model.AudioMode
import com.example.model.FreePondTool
import com.example.model.GameMode
import com.example.ui.canvas.PondCanvas
import com.example.ui.theme.MutedMistText
import com.example.ui.theme.PaleCyanGlow
import com.example.ui.theme.PondCardBorder
import com.example.ui.theme.PondCardSurface
import com.example.ui.theme.SoftLotusPink
import com.example.ui.theme.SoftMistText
import com.example.ui.theme.WarmGoldAccent
import com.example.viewmodel.CompletionResult
import com.example.viewmodel.RippleGardenUiState

@Composable
fun GameScreen(
    uiState: RippleGardenUiState,
    simulation: PondSimulation,
    frameTickProvider: () -> Long,
    audioPulseProvider: () -> Float = { 0f },
    onPondTap: (Float, Float, Float) -> Unit,
    onPondSkim: (Float, Float) -> Unit,
    onTouchContact: (Float, Float) -> Unit = { _, _ -> },
    onChargePeak: (Float) -> Unit = {},
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    onHint: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenSoundSanctuary: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onNextLevel: () -> Unit,
    onSelectFreePondTool: (FreePondTool) -> Unit,
    onToggleSoftRain: () -> Unit,
    onCycleFreePondTheme: () -> Unit
) {
    var zenViewHidden by remember { mutableStateOf(false) }

    BackHandler {
        when {
            zenViewHidden -> zenViewHidden = false
            uiState.isPaused -> onTogglePause()
            else -> onBack()
        }
    }

    val allowSkim = uiState.mode == GameMode.FREE_POND && uiState.freePondTool == FreePondTool.RIPPLE
    val allowCharge = uiState.mode != GameMode.FREE_POND || uiState.freePondTool == FreePondTool.RIPPLE

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Full-bleed interactive pond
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
            enableChargeRipple = allowCharge,
            onPondTap = onPondTap,
            onPondSkim = if (allowSkim) onPondSkim else null,
            onTouchContact = onTouchContact,
            onChargePeak = if (allowCharge) onChargePeak else null,
            modifier = Modifier.fillMaxSize()
        )

        // 2. Minimal floating top HUD (hidden smoothly in Zen Photo View)
        AnimatedVisibility(
            visible = !zenViewHidden,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HudCircleButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.btn_back),
                    testTag = "game_back_button",
                    onClick = onBack
                )

                // Subtle center level pill
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PondCardSurface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, PondCardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val headerText = when (uiState.mode) {
                            GameMode.PUZZLE -> "Pond ${uiState.activeLevelId}  •  ${uiState.activeLevelTitle}"
                            GameMode.FREE_POND -> stringResource(R.string.btn_free_pond)
                            GameMode.ENDLESS -> "Endless Stage ${uiState.endlessStage}"
                            GameMode.DAILY_POND -> uiState.activeLevelTitle
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelLarge,
                            color = SoftMistText
                        )
                        if (uiState.mode != GameMode.FREE_POND) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val withinGuide = uiState.recommendedRipples > 0 && uiState.rippleCount <= uiState.recommendedRipples
                                val subText = if (uiState.recommendedRipples > 0) {
                                    "Ripples ${uiState.rippleCount}  •  Guide ${uiState.recommendedRipples}"
                                } else {
                                    "Ripples ${uiState.rippleCount}"
                                }
                                Text(
                                    text = subText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (withinGuide && uiState.rippleCount > 0) WarmGoldAccent.copy(alpha = 0.92f) else MutedMistText
                                )
                                if (uiState.totalFlowerCount > 1) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        for (idx in 0 until uiState.totalFlowerCount.coerceAtMost(5)) {
                                            val isBloomed = idx < uiState.bloomedFlowerCount
                                            val dotScale by animateFloatAsState(
                                                targetValue = if (isBloomed) 1.25f else 0.92f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                ),
                                                label = "hud_bloom_dot_$idx"
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .graphicsLayer {
                                                        scaleX = dotScale
                                                        scaleY = dotScale
                                                    }
                                                    .background(
                                                        color = if (isBloomed) WarmGoldAccent else Color(0x3CFFFFFF),
                                                        shape = CircleShape
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Right quiet Sound Sanctuary + Pause controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isSilent = uiState.settings.audioMode == AudioMode.SILENT
                    HudCircleButton(
                        icon = if (isSilent) Icons.Rounded.MusicOff else Icons.Rounded.MusicNote,
                        contentDescription = stringResource(R.string.btn_sound_sanctuary),
                        testTag = "game_sound_sanctuary_button",
                        onClick = onOpenSoundSanctuary
                    )
                    HudCircleButton(
                        icon = Icons.Rounded.Pause,
                        contentDescription = stringResource(R.string.btn_pause),
                        testTag = "game_pause_button",
                        onClick = onTogglePause
                    )
                }
            }

            // Secondary quiet action pills for Puzzle & Endless (Undo, Reset, Hint)
            if (uiState.mode != GameMode.FREE_POND) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.canUndo) {
                        HudCompactPill(
                            icon = Icons.AutoMirrored.Rounded.Undo,
                            label = stringResource(R.string.btn_undo),
                            testTag = "game_undo_button",
                            onClick = onUndo
                        )
                    }
                    HudCompactPill(
                        icon = Icons.Rounded.Refresh,
                        label = stringResource(R.string.btn_reset),
                        testTag = "game_reset_button",
                        onClick = onReset
                    )
                    HudCompactPill(
                        icon = Icons.Rounded.Lightbulb,
                        label = stringResource(R.string.btn_hint),
                        testTag = "game_hint_button",
                        onClick = onHint
                    )
                }
            }

            // Subtle 3-step onboarding whisper (non-blocking)
            AnimatedVisibility(
                visible = uiState.onboardingStep in 1..3 && uiState.completion == null,
                enter = fadeIn() + slideInVertically { -12 },
                exit = fadeOut()
            ) {
                val prompt = when (uiState.onboardingStep) {
                    1 -> stringResource(R.string.onboarding_step_1)
                    2 -> stringResource(R.string.onboarding_step_2)
                    else -> stringResource(R.string.onboarding_step_3)
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PondCardSurface.copy(alpha = 0.84f),
                    border = BorderStroke(1.dp, WarmGoldAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.padding(top = 10.dp)
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftMistText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }

            // Floating golden Harmonic Bloom combo whisper when multiple flowers bloom in rhythm
            AnimatedVisibility(
                visible = uiState.harmonicBannerText != null && uiState.completion == null,
                enter = fadeIn() + scaleIn(initialScale = 0.88f),
                exit = fadeOut()
            ) {
                val harmonicMsg = uiState.harmonicBannerText
                if (harmonicMsg != null) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xD8142B39),
                        border = BorderStroke(1.dp, WarmGoldAccent.copy(alpha = 0.72f)),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = WarmGoldAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = harmonicMsg,
                                style = MaterialTheme.typography.labelLarge,
                                color = WarmGoldAccent
                            )
                        }
                    }
                }
            }

            // Gentle hint or level discovery whisper (e.g. Resonance Bells / Swirling Eddies)
            val tipText = when {
                uiState.showHintBanner && uiState.onboardingStep == 0 -> stringResource(R.string.hint_active_message)
                uiState.activeLevelTip != null && uiState.onboardingStep == 0 && uiState.completion == null -> uiState.activeLevelTip
                else -> null
            }
            AnimatedVisibility(
                visible = tipText != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                if (tipText != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = PondCardSurface.copy(alpha = 0.80f),
                        border = BorderStroke(1.dp, PaleCyanGlow.copy(alpha = 0.42f)),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(
                            text = tipText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftMistText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
        }

        // Subtle corner restore button while in Zen Photo View (Free Pond)
        AnimatedVisibility(
            visible = zenViewHidden,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(14.dp)
        ) {
            HudCircleButton(
                icon = Icons.Rounded.Visibility,
                contentDescription = "Show controls",
                testTag = "zen_view_restore_button",
                onClick = { zenViewHidden = false }
            )
        }

        // 3. Free Pond bottom sandbox toolbar
        if (uiState.mode == GameMode.FREE_POND && !zenViewHidden) {
            FreePondToolbar(
                selectedTool = uiState.freePondTool,
                softRainEnabled = uiState.softRainEnabled,
                onSelectTool = onSelectFreePondTool,
                onToggleSoftRain = onToggleSoftRain,
                onCycleTheme = onCycleFreePondTheme,
                onToggleZenView = { zenViewHidden = true },
                onResetPond = onReset,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            )
        }

        // 4. Pause overlay
        AnimatedVisibility(
            visible = uiState.isPaused,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            PauseOverlay(
                title = uiState.activeLevelTitle,
                onResume = onTogglePause,
                onRestart = onReset,
                onSettings = onOpenSettings,
                onReturnGarden = onBack
            )
        }

        // 5. Brief serene Level Completion overlay
        AnimatedVisibility(
            visible = uiState.completion != null,
            enter = fadeIn() + scaleIn(initialScale = 0.94f),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            val result = uiState.completion
            if (result != null) {
                CompletionOverlay(
                    result = result,
                    onNext = onNextLevel,
                    onReplay = onReset,
                    onReturnGarden = onBack
                )
            }
        }
    }
}

@Composable
private fun HudCircleButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = PondCardSurface.copy(alpha = 0.74f),
        border = BorderStroke(1.dp, PondCardBorder),
        modifier = Modifier.size(48.dp)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxSize()
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = SoftMistText,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun HudCompactPill(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = PondCardSurface.copy(alpha = 0.70f),
        border = BorderStroke(1.dp, PondCardBorder),
        modifier = Modifier
            .height(40.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = PaleCyanGlow,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = SoftMistText
            )
        }
    }
}

@Composable
private fun FreePondToolbar(
    selectedTool: FreePondTool,
    softRainEnabled: Boolean,
    onSelectTool: (FreePondTool) -> Unit,
    onToggleSoftRain: () -> Unit,
    onCycleTheme: () -> Unit,
    onToggleZenView: () -> Unit,
    onResetPond: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = PondCardSurface.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, PondCardBorder),
        modifier = modifier.widthIn(max = 580.dp)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SandboxToolChip(
                icon = Icons.Rounded.WaterDrop,
                label = stringResource(R.string.tool_ripple),
                selected = selectedTool == FreePondTool.RIPPLE,
                testTag = "sandbox_tool_ripple",
                onClick = { onSelectTool(FreePondTool.RIPPLE) }
            )
            SandboxToolChip(
                icon = Icons.Rounded.AutoAwesome,
                label = stringResource(R.string.tool_seed),
                selected = selectedTool == FreePondTool.SEED,
                testTag = "sandbox_tool_seed",
                onClick = { onSelectTool(FreePondTool.SEED) }
            )
            SandboxToolChip(
                icon = Icons.Rounded.FilterVintage,
                label = stringResource(R.string.tool_flower),
                selected = selectedTool == FreePondTool.FLOWER,
                testTag = "sandbox_tool_flower",
                onClick = { onSelectTool(FreePondTool.FLOWER) }
            )
            SandboxToolChip(
                icon = Icons.Rounded.NotificationsActive,
                label = "Bell",
                selected = selectedTool == FreePondTool.BELL,
                testTag = "sandbox_tool_bell",
                onClick = { onSelectTool(FreePondTool.BELL) }
            )
            SandboxToolChip(
                icon = Icons.Rounded.Cyclone,
                label = stringResource(R.string.tool_eddy),
                selected = selectedTool == FreePondTool.EDDY,
                testTag = "sandbox_tool_eddy",
                onClick = { onSelectTool(FreePondTool.EDDY) }
            )
            SandboxToolChip(
                icon = Icons.Rounded.Circle,
                label = stringResource(R.string.tool_stone),
                selected = selectedTool == FreePondTool.STONE,
                testTag = "sandbox_tool_stone",
                onClick = { onSelectTool(FreePondTool.STONE) }
            )
            SandboxToolChip(
                icon = Icons.Rounded.Air,
                label = stringResource(R.string.tool_current),
                selected = selectedTool == FreePondTool.CURRENT,
                testTag = "sandbox_tool_current",
                onClick = { onSelectTool(FreePondTool.CURRENT) }
            )
            SandboxToolChip(
                icon = Icons.Rounded.Spa,
                label = stringResource(R.string.tool_glow_plant),
                selected = selectedTool == FreePondTool.GLOW_PLANT,
                testTag = "sandbox_tool_glow",
                onClick = { onSelectTool(FreePondTool.GLOW_PLANT) }
            )
            SandboxToolChip(
                icon = Icons.Rounded.Grain,
                label = stringResource(R.string.tool_rain),
                selected = softRainEnabled,
                testTag = "sandbox_tool_rain",
                onClick = onToggleSoftRain
            )
            SandboxToolChip(
                icon = Icons.Rounded.Palette,
                label = stringResource(R.string.tool_theme),
                selected = false,
                testTag = "sandbox_tool_theme",
                onClick = onCycleTheme
            )
            SandboxToolChip(
                icon = Icons.Rounded.VisibilityOff,
                label = "Zen View",
                selected = false,
                testTag = "sandbox_tool_zen_view",
                onClick = onToggleZenView
            )
            SandboxToolChip(
                icon = Icons.Rounded.Refresh,
                label = stringResource(R.string.tool_clear),
                selected = false,
                testTag = "sandbox_tool_reset",
                onClick = onResetPond
            )
        }
    }
}

@Composable
private fun SandboxToolChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) PaleCyanGlow.copy(alpha = 0.24f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, PaleCyanGlow.copy(alpha = 0.72f)) else null,
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) PaleCyanGlow else MutedMistText,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) SoftMistText else MutedMistText
            )
        }
    }
}

@Composable
private fun PauseOverlay(
    title: String,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSettings: () -> Unit,
    onReturnGarden: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9A061017)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = PondCardSurface,
            border = BorderStroke(1.dp, PondCardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp)
                .widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = SoftMistText,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Take a quiet breath whenever you wish.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedMistText,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pause_resume_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PaleCyanGlow,
                        contentColor = Color(0xFF0A242B)
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_resume))
                }

                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_restart_button"),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, PondCardBorder)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = SoftMistText)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_reset), color = SoftMistText)
                }

                OutlinedButton(
                    onClick = onSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_settings_button"),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, PondCardBorder)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = SoftMistText)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_settings), color = SoftMistText)
                }

                OutlinedButton(
                    onClick = onReturnGarden,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_return_button"),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, PondCardBorder)
                ) {
                    Text(stringResource(R.string.btn_return_garden), color = MutedMistText)
                }
            }
        }
    }
}

@Composable
private fun CompletionOverlay(
    result: CompletionResult,
    onNext: () -> Unit,
    onReplay: () -> Unit,
    onReturnGarden: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x78061017)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = PondCardSurface,
            border = BorderStroke(1.dp, WarmGoldAccent.copy(alpha = 0.42f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp)
                .widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(WarmGoldAccent.copy(alpha = 0.34f), Color.Transparent)
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Spa,
                        contentDescription = null,
                        tint = WarmGoldAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when {
                        result.isDaily -> "Daily Pond Bloomed"
                        result.isEndless -> stringResource(R.string.endless_complete_title)
                        else -> stringResource(R.string.level_complete_title)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = SoftMistText,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when {
                        result.isDaily -> "Ritual #${result.stageOrLevelNumber}  •  ${result.ripplesUsed} ripples"
                        result.isEndless -> "Stage ${result.stageOrLevelNumber} complete  •  ${result.ripplesUsed} ripples"
                        else -> "Pond ${result.stageOrLevelNumber}  •  ${result.ripplesUsed} ripples (guide ${result.recommendedRipples})"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedMistText,
                    textAlign = TextAlign.Center
                )

                val badgeText = when {
                    result.maxHarmonicChain >= 2 -> "Harmonic Bloom ×${result.maxHarmonicChain}"
                    result.petalsEarned == 3 && result.ripplesUsed <= result.recommendedRipples -> "Perfect Stillness"
                    else -> null
                }
                if (badgeText != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = CircleShape,
                        color = WarmGoldAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, WarmGoldAccent.copy(alpha = 0.48f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = WarmGoldAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmGoldAccent
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Staggered spring-animated blooming petals reward row (1..3)
                var revealedPetals by remember(result) { mutableIntStateOf(0) }
                LaunchedEffect(result) {
                    revealedPetals = 0
                    for (step in 1..result.petalsEarned) {
                        delay(170L)
                        revealedPetals = step
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 1..3) {
                        val earned = i <= result.petalsEarned
                        val revealed = i <= revealedPetals
                        val petalScale by animateFloatAsState(
                            targetValue = if (revealed) 1.0f else if (earned) 0.55f else 0.90f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow
                            ),
                            label = "petal_bloom_$i"
                        )
                        val petalColor = if (i == 2) SoftLotusPink else WarmGoldAccent
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .graphicsLayer {
                                    scaleX = petalScale
                                    scaleY = petalScale
                                }
                                .background(
                                    brush = Brush.radialGradient(
                                        colors = if (revealed) {
                                            listOf(petalColor.copy(alpha = 0.34f), petalColor.copy(alpha = 0.08f))
                                        } else {
                                            listOf(Color(0x18FFFFFF), Color(0x0AFFFFFF))
                                        }
                                    ),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFlorist,
                                contentDescription = if (earned) "Earned petal $i" else "Optional petal $i",
                                tint = if (revealed) petalColor else Color(0x38FFFFFF),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (result.hasNextLevel) {
                    Button(
                        onClick = onNext,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("complete_next_button"),
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (result.nextRequiresUnlock) WarmGoldAccent else PaleCyanGlow,
                            contentColor = Color(0xFF0A242B)
                        )
                    ) {
                        Text(
                            text = when {
                                result.nextRequiresUnlock -> "Unlock Twilight Pond & More"
                                result.isEndless -> "Next Stage"
                                else -> stringResource(R.string.btn_next_level)
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReplay,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("complete_replay_button"),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, PondCardBorder)
                    ) {
                        Text(stringResource(R.string.btn_replay), color = SoftMistText)
                    }
                    OutlinedButton(
                        onClick = onReturnGarden,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("complete_garden_button"),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, PondCardBorder)
                    ) {
                        Text("Garden", color = MutedMistText)
                    }
                }
            }
        }
    }
}
