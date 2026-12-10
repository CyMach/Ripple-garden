package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.GameScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LevelSelectScreen
import com.example.ui.screens.SanctuaryStoreScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RippleGardenTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.RippleGardenViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            RippleGardenTheme {
                RippleGardenApp()
            }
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
    val frameTick by viewModel.frameTick.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = LocalContext.current.findActivity()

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
    LaunchedEffect(batterySaver) {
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

    Crossfade(
        targetState = uiState.screen,
        animationSpec = tween(durationMillis = if (uiState.settings.reducedMotion) 120 else 280),
        label = "screen_crossfade"
    ) { screen ->
        when (screen) {
            AppScreen.HOME -> HomeScreen(
                uiState = uiState,
                simulation = viewModel.simulation,
                frameTick = frameTick,
                onPondTap = viewModel::onPondTapped,
                onPondSkim = viewModel::onPondSkimmed,
                onContinue = viewModel::continueJourney,
                onOpenDailyPond = viewModel::startDailyPond,
                onOpenPuzzleGarden = viewModel::openLevelSelect,
                onOpenFreePond = viewModel::startFreePond,
                onOpenEndlessGarden = { viewModel.startEndlessGarden() },
                onOpenStore = { viewModel.openStore(AppScreen.HOME) },
                onOpenSettings = { viewModel.openSettings(AppScreen.HOME) },
                onCycleTheme = viewModel::cycleHomeTheme
            )

            AppScreen.LEVEL_SELECT -> LevelSelectScreen(
                uiState = uiState,
                onBack = viewModel::navigateHome,
                onSelectLevel = viewModel::startPuzzleLevel,
                onOpenStore = { viewModel.openStore(AppScreen.LEVEL_SELECT) }
            )

            AppScreen.GAME -> GameScreen(
                uiState = uiState,
                simulation = viewModel.simulation,
                frameTick = frameTick,
                onPondTap = viewModel::onPondTapped,
                onPondSkim = viewModel::onPondSkimmed,
                onBack = viewModel::navigateHome,
                onUndo = viewModel::undoRipple,
                onReset = viewModel::resetCurrentPond,
                onHint = viewModel::requestHint,
                onTogglePause = viewModel::togglePause,
                onOpenSettings = { viewModel.openSettings(AppScreen.GAME) },
                onNextLevel = viewModel::nextLevelOrStage,
                onSelectFreePondTool = viewModel::selectFreePondTool,
                onCycleFreePondTheme = viewModel::cycleFreePondTheme
            )

            AppScreen.SETTINGS -> SettingsScreen(
                uiState = uiState,
                onBack = viewModel::closeSettings,
                onAudioModeChange = viewModel::setAudioMode,
                onMusicVolumeChange = viewModel::setMusicVolume,
                onSfxVolumeChange = viewModel::setSfxVolume,
                onAmbientVolumeChange = viewModel::setAmbientVolume,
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
}
