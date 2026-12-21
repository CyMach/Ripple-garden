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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.isFirebaseConfigured
import com.example.auth.signOutGoogleAccount
import com.example.model.GameWorld
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BootAudioNoticeOverlay
import com.example.ui.screens.GameScreen
import com.example.ui.screens.GardenJournalOverlay
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LevelSelectScreen
import com.example.ui.screens.MultiplayerHubScreen
import com.example.ui.screens.PlayerProfileScreen
import com.example.ui.screens.SanctuaryStoreScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SoundSanctuaryOverlay
import com.example.ui.screens.WorldsHubScreen
import com.example.ui.theme.RippleGardenTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.RippleGardenViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            RippleGardenRoot()
        }
    }
}

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun RippleGardenRoot() {
    val context = LocalContext.current
    val application = context.applicationContext as android.app.Application
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val rootScope = rememberCoroutineScope()

    val firebaseReady = remember(application) { isFirebaseConfigured(application) }
    var currentUser by remember(firebaseReady) {
        mutableStateOf(if (firebaseReady) Firebase.auth.currentUser else null)
    }
    DisposableEffect(firebaseReady) {
        if (!firebaseReady) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    val user = currentUser
    if (user == null) {
        RippleGardenTheme(gameWorld = GameWorld.CLASSIC_GARDEN) {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = if (firebaseReady) Firebase.auth.currentUser else null
                }
            )
        }
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: RippleGardenViewModel = viewModel(
                key = uid,
                factory = RippleGardenViewModel.factory(
                    application = application,
                    userId = uid,
                    displayName = user.displayName.orEmpty(),
                    email = user.email.orEmpty(),
                    photoUrl = user.photoUrl?.toString()
                )
            )
            RippleGardenApp(
                viewModel = viewModel,
                onSignOut = {
                    viewModel.detachCloudListenersForSignOut()
                    signOutGoogleAccount(
                        credentialManager = credentialManager,
                        scope = rootScope,
                        onSignOutComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}

@Composable
fun RippleGardenApp(
    viewModel: RippleGardenViewModel,
    onSignOut: () -> Unit = {}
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
                        onOpenMultiplayer = viewModel::openMultiplayerHub,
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
                        },
                        onRetryMultiplayerSync = viewModel::retryMultiplayerSync,
                        onWaitMultiplayerSync = viewModel::waitMultiplayerSync,
                        onLeaveMultiplayer = viewModel::leaveMultiplayerSession
                    )

                    AppScreen.MULTIPLAYER_HUB -> MultiplayerHubScreen(
                        mpState = uiState.multiplayer,
                        onBack = viewModel::navigateHome,
                        onPermissionsUpdated = viewModel::refreshMultiplayerPermissions,
                        onStartScan = viewModel::startMultiplayerScan,
                        onStopScan = viewModel::stopMultiplayerScan,
                        onAddManualPlayer = viewModel::addManualMultiplayerPlayer,
                        onAddNearbyPlayer = viewModel::addNearbyMultiplayerPlayer,
                        onOpenProfile = viewModel::openMultiplayerProfile,
                        onDeletePlayer = viewModel::deleteMultiplayerPlayer,
                        onAcceptInvite = viewModel::acceptMultiplayerInvite,
                        onDeclineInvite = viewModel::declineMultiplayerInvite,
                        onUnblockPlayer = viewModel::unblockMultiplayerPlayer,
                        onStartSharedSession = viewModel::startHostMultiplayerSession
                    )

                    AppScreen.PLAYER_PROFILE -> PlayerProfileScreen(
                        profile = uiState.multiplayer.selectedProfile,
                        barSlots = uiState.multiplayer.barSlots,
                        achievements = uiState.multiplayer.selectedProfileAchievements,
                        statusBanner = uiState.multiplayer.statusBanner,
                        onBack = viewModel::closeMultiplayerProfile,
                        onRequestPlayTogether = viewModel::inviteMultiplayerPlayer,
                        onBlockAccount = viewModel::blockMultiplayerPlayer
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
                        onSyncNow = viewModel::syncNow,
                        onSignOut = onSignOut,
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
