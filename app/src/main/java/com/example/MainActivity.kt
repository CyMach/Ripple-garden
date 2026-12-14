package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.BootAudioNoticeOverlay
import com.example.ui.screens.GameScreen
import com.example.ui.screens.GardenJournalOverlay
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LevelSelectScreen
import com.example.ui.screens.SanctuaryStoreScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SoundSanctuaryOverlay
import com.example.model.GameWorld
import com.example.ui.screens.WorldsHubScreen
import com.example.ui.theme.RippleGardenTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.RippleGardenViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            RippleGardenApp()
        }
    }
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun RippleGardenApp(
    viewModel: RippleGardenViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = LocalContext.current.findActivity()

    // Lambdas passed into PondCanvas DrawScope — never trigger Compose recomposition at 60fps
    val frameTickProvider = remember(viewModel) {
        { viewModel.frameTickState.longValue }
    }
    val audioPulseProvider = remember(viewModel) {
        { viewModel.currentAudioPulse }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onLifecyclePaused()
                Lifecycle.Event.ON_RESUME -> viewModel.onLifecycleResumed()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val batterySaver = uiState.settings.batterySaver30Fps
    val canvasActive = uiState.screen == AppScreen.HOME || uiState.screen == AppScreen.GAME
    LaunchedEffect(batterySaver, canvasActive) {
        if (!canvasActive) return@LaunchedEffect
        var lastNanos = 0L
        val minFrameNanos = if (batterySaver) 33_333_333L else 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                } else {
                    val elapsed = frameNanos - lastNanos
                    if (elapsed >= minFrameNanos) {
                        val dt = (elapsed / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                        lastNanos = frameNanos
                        viewModel.stepSimulation(dt)
                    }
                }
            }
        }
    }

    RippleGardenTheme(gameWorld = uiState.settings.gameWorld) {
        Box(modifier = Modifier.fillMaxSize()) {
            Crossfade(
                targetState = uiState.screen,
                animationSpec = tween(durationMillis = if (uiState.settings.reducedMotion) 120 else 260),
                label = "screen_crossfade"
            ) { screen ->
                when (screen) {
                    AppScreen.HOME -> HomeScreen(
                        uiState = uiState,
                        simulation = viewModel.simulation,
                        frameTickProvider = frameTickProvider,
                        audioPulseProvider = audioPulseProvider,
                        onPondTap = viewModel::onPondTapped,
                        onPondSkim = viewModel::onPondSkimmed,
                        onContinue = viewModel::continueJourney,
                        onOpenDailyPond = viewModel::startDailyPond,
                        onOpenPuzzleGarden = viewModel::openLevelSelect,
                        onOpenFreePond = viewModel::startFreePond,
                        onOpenEndlessGarden = { viewModel.startEndlessGarden() },
                        onOpenStore = { viewModel.openStore(AppScreen.HOME) },
                        onOpenSettings = { viewModel.openSettings(AppScreen.HOME) },
                        onOpenJournal = viewModel::openJournal,
                        onOpenSoundSanctuary = viewModel::openSoundSanctuary,
                        onCycleTheme = viewModel::cycleHomeTheme,
                        onSelectWorld = viewModel::selectGameWorld,
                        onOpenWorldsHub = { viewModel.openWorldsHub(AppScreen.HOME) }
                    )

                    AppScreen.WORLDS -> WorldsHubScreen(
                        activeWorld = uiState.settings.gameWorld,
                        onBack = viewModel::closeWorldsHub,
                        onSelectWorld = viewModel::selectGameWorld,
                        onSelectAndPlay = { world ->
                            viewModel.selectGameWorld(world)
                            viewModel.continueJourney()
                        }
                    )

                    AppScreen.LEVEL_SELECT -> LevelSelectScreen(
                        uiState = uiState,
                        onBack = viewModel::navigateHome,
                        onSelectLevel = viewModel::startPuzzleLevel,
                        onOpenStore = { viewModel.openStore(AppScreen.LEVEL_SELECT) },
                        onOpenJournal = viewModel::openJournal
                    )

                    AppScreen.GAME -> GameScreen(
                        uiState = uiState,
                        simulation = viewModel.simulation,
                        frameTickProvider = frameTickProvider,
                        audioPulseProvider = audioPulseProvider,
                        onPondTap = viewModel::onPondTapped,
                        onPondSkim = viewModel::onPondSkimmed,
                        onTouchContact = viewModel::onPondTouchContact,
                        onChargePeak = viewModel::onPondChargePeak,
                        onBack = viewModel::navigateHome,
                        onUndo = viewModel::undoRipple,
                        onReset = viewModel::resetCurrentPond,
                        onHint = viewModel::requestHint,
                        onTogglePause = viewModel::togglePause,
                        onOpenSoundSanctuary = viewModel::openSoundSanctuary,
                        onOpenSettings = { viewModel.openSettings(AppScreen.GAME) },
                        onOpenWorldsHub = { viewModel.openWorldsHub(AppScreen.GAME) },
                        onNextLevel = viewModel::nextLevelOrStage,
                        onSelectFreePondTool = viewModel::selectFreePondTool,
                        onToggleSoftRain = viewModel::toggleFreePondSoftRain,
                        onCycleFreePondTheme = {
                            if (GameWorld.ENABLE_EXTRA_WORLDS && uiState.settings.gameWorld.isArcadeWorld) {
                                viewModel.cycleGameWorld()
                            } else {
                                viewModel.cycleFreePondTheme()
                            }
                        }
                    )

                    AppScreen.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        onBack = viewModel::closeSettings,
                        onGameWorldChange = viewModel::selectGameWorld,
                        onOpenWorldsHub = { viewModel.openWorldsHub(AppScreen.SETTINGS) },
                        onAudioModeChange = viewModel::setAudioMode,
                        onAcousticEnsembleChange = viewModel::setAcousticEnsemble,
                        onPreviewHarmony = viewModel::previewHarmonyChord,
                        onMusicVolumeChange = viewModel::previewMusicVolume,
                        onSfxVolumeChange = viewModel::previewSfxVolume,
                        onAmbientVolumeChange = viewModel::previewAmbientVolume,
                        onVolumeCommit = viewModel::commitVolumeSettings,
                        onHapticsChange = viewModel::setHapticsEnabled,
                        onReducedMotionChange = viewModel::setReducedMotion,
                        onHighContrastChange = viewModel::setHighContrast,
                        onBatterySaverChange = viewModel::setBatterySaver30Fps,
                        onThemeChange = viewModel::setPreferredTheme,
                        onFlowerStyleChange = viewModel::setFlowerStyle,
                        onParticleStyleChange = viewModel::setParticleStyle,
                        onKoiStyleChange = viewModel::setKoiStyle,
                        onSoundscapeStyleChange = viewModel::setSoundscapeStyle,
                        onOpenStore = { viewModel.openStore(AppScreen.SETTINGS) },
                        onResetProgress = viewModel::resetProgress,
                        onToggleDebugPreviewProduct = viewModel::toggleDebugPreviewProduct,
                        onClearDebugPreviewProducts = viewModel::clearDebugPreviewProducts
                    )

                    AppScreen.STORE -> SanctuaryStoreScreen(
                        uiState = uiState,
                        onBack = viewModel::closeStore,
                        onPurchase = { product -> viewModel.purchaseProduct(activity, product) },
                        onRestorePurchases = viewModel::restorePurchases,
                        onDismissMessage = viewModel::dismissBillingMessage
                    )
                }
            }

            AnimatedVisibility(
                visible = uiState.showJournalSheet,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(180))
            ) {
                GardenJournalOverlay(
                    uiState = uiState,
                    onDismiss = viewModel::closeJournal,
                    onSelectFlowerStyle = viewModel::setFlowerStyle,
                    onSelectParticleStyle = viewModel::setParticleStyle
                )
            }

            AnimatedVisibility(
                visible = uiState.showSoundSanctuary,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(180))
            ) {
                SoundSanctuaryOverlay(
                    uiState = uiState,
                    audioPulseProvider = audioPulseProvider,
                    onDismiss = viewModel::closeSoundSanctuary,
                    onAudioModeChange = viewModel::setAudioMode,
                    onEnsembleChange = viewModel::setAcousticEnsemble,
                    onMusicVolumeChange = viewModel::previewMusicVolume,
                    onSfxVolumeChange = viewModel::previewSfxVolume,
                    onAmbientVolumeChange = viewModel::previewAmbientVolume,
                    onVolumeCommit = viewModel::commitVolumeSettings,
                    onPreviewChord = viewModel::previewHarmonyChord
                )
            }

            AnimatedVisibility(
                visible = uiState.showBootAudioNotice,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(if (uiState.settings.reducedMotion) 220 else 650))
            ) {
                BootAudioNoticeOverlay(
                    reducedMotion = uiState.settings.reducedMotion,
                    audioPulseProvider = audioPulseProvider,
                    onAutoDismiss = { viewModel.dismissBootAudioNotice(fromUserTap = false) },
                    onUserDismiss = { viewModel.dismissBootAudioNotice(fromUserTap = true) }
                )
            }
        }
    }
}
