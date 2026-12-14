package com.example.viewmodel

import android.app.Activity
import android.app.Application
import androidx.compose.runtime.mutableLongStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.audio.HapticFeedbackHelper
import com.example.audio.MusicContext
import com.example.audio.PondAudioEngine
import com.example.billing.PlayBillingManager
import com.example.data.DailyPondGenerator
import com.example.data.EndlessGenerator
import com.example.data.GameRepository
import com.example.data.LevelCatalog
import com.example.engine.PondSimulation
import com.example.model.AcousticEnsemble
import com.example.model.AudioMode
import com.example.model.BillingUiState
import com.example.model.Entitlements
import com.example.model.FlowerStyle
import com.example.model.FreePondTool
import com.example.model.GameMode
import com.example.model.GameProgress
import com.example.model.GameWorld
import com.example.model.KoiStyle
import com.example.model.ParticleStyle
import com.example.model.PondTheme
import com.example.model.SimulationEvent
import com.example.model.SoundscapeStyle
import com.example.model.StoreProduct
import com.example.model.UserSettings
import com.example.ui.theme.worldStyleFor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen {
    HOME,
    WORLDS,
    LEVEL_SELECT,
    GAME,
    SETTINGS,
    STORE
}

data class CompletionResult(
    val ripplesUsed: Int,
    val recommendedRipples: Int,
    val petalsEarned: Int,
    val isEndless: Boolean,
    val isDaily: Boolean = false,
    val stageOrLevelNumber: Int,
    val hasNextLevel: Boolean,
    val nextRequiresUnlock: Boolean = false,
    val maxHarmonicChain: Int = 1
)

data class RippleGardenUiState(
    val screen: AppScreen = AppScreen.HOME,
    val returnScreenFromSettings: AppScreen = AppScreen.HOME,
    val returnScreenFromStore: AppScreen = AppScreen.HOME,
    val returnScreenFromWorlds: AppScreen = AppScreen.HOME,
    val mode: GameMode = GameMode.PUZZLE,
    val activeTheme: PondTheme = PondTheme.TWILIGHT,
    val activeLevelId: Int = 1,
    val activeLevelTitle: String = "First Ripple",
    val activeLevelTip: String? = null,
    val todayDailyKey: String = DailyPondGenerator.todayKey(),
    val endlessStage: Int = 1,
    val rippleCount: Int = 0,
    val recommendedRipples: Int = 2,
    val bloomedFlowerCount: Int = 0,
    val totalFlowerCount: Int = 1,
    val canUndo: Boolean = false,
    val isPaused: Boolean = false,
    val freePondTool: FreePondTool = FreePondTool.RIPPLE,
    val softRainEnabled: Boolean = false,
    val harmonicBannerText: String? = null,
    val showJournalSheet: Boolean = false,
    val showSoundSanctuary: Boolean = false,
    val showBootAudioNotice: Boolean = true,
    val currentChordName: String = "D min9",
    val currentKeyLabel: String = "D Dorian • Dusk",
    val onboardingStep: Int = 0,
    val showHintBanner: Boolean = false,
    val completion: CompletionResult? = null,
    val progress: GameProgress = GameProgress(),
    val settings: UserSettings = UserSettings(),
    val entitlements: Entitlements = Entitlements(),
    val billing: BillingUiState = BillingUiState(),
    val debugPreviewProductIds: Set<String> = emptySet(),
    val isIntegrityTrusted: Boolean = true
)

class RippleGardenViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GameRepository(application.applicationContext)
    val simulation = PondSimulation()
    private val audioEngine = PondAudioEngine(application.applicationContext)
    val currentAudioPulse: Float
        get() = audioEngine.currentAudioPulse
    private val haptics = HapticFeedbackHelper(application.applicationContext)
    private val billingManager = PlayBillingManager(
        context = application.applicationContext,
        scope = viewModelScope,
        onPurchasesVerified = { productIds ->
            repository.recordVerifiedPurchases(productIds)
        },
        onPurchasesReconciled = { authoritativeIds ->
            repository.reconcileVerifiedPurchases(authoritativeIds)
        }
    )

    private val _uiState = MutableStateFlow(
        RippleGardenUiState(isIntegrityTrusted = repository.isAppIntegrityTrusted)
    )
    val uiState: StateFlow<RippleGardenUiState> = _uiState.asStateFlow()

    /**
     * Compose snapshot tick read strictly inside PondCanvas DrawScope so the 60fps pond
     * never triggers Compose recomposition on buttons, HUD pills, cards, or screens.
     */
    val frameTickState = mutableLongStateOf(0L)

    private var onboardingTimer = 0f
    private var musicSyncTimer = 0f
    private var appInBackground = false
    private var harmonicBannerJob: Job? = null

    init {
        simulation.loadHomeBackdropPond()
        audioEngine.start()
        syncMusicContext()

        viewModelScope.launch {
            repository.migrateLegacyEntitlementsIfNeeded()
            billingManager.startConnection()
        }

        viewModelScope.launch {
            repository.progressFlow.collect { progress ->
                _uiState.update { state ->
                    val theme = resolveActiveTheme(
                        state = state,
                        settings = state.settings,
                        progress = progress,
                        entitlements = state.entitlements
                    )
                    state.copy(progress = progress, activeTheme = theme)
                }
            }
        }

        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                audioEngine.updateSettings(settings)
                _uiState.update { state ->
                    val theme = resolveActiveTheme(
                        state = state,
                        settings = settings,
                        progress = state.progress,
                        entitlements = state.entitlements
                    )
                    state.copy(settings = settings, activeTheme = theme)
                }
                syncMusicContext()
            }
        }

        viewModelScope.launch {
            repository.entitlementsFlow.collect { entitlements ->
                _uiState.update { state ->
                    val theme = resolveActiveTheme(
                        state = state,
                        settings = state.settings,
                        progress = state.progress,
                        entitlements = entitlements
                    )
                    state.copy(entitlements = entitlements, activeTheme = theme)
                }
                syncMusicContext()
            }
        }

        viewModelScope.launch {
            billingManager.billingState.collect { billing ->
                _uiState.update { it.copy(billing = billing) }
            }
        }

        if (BuildConfig.DEBUG) {
            viewModelScope.launch {
                repository.debugPreviewProductsFlow.collect { previewIds ->
                    _uiState.update { it.copy(debugPreviewProductIds = previewIds) }
                }
            }
        }
    }

    fun onLifecyclePaused() {
        appInBackground = true
        audioEngine.setPaused(true)
    }

    fun onLifecycleResumed() {
        appInBackground = false
        audioEngine.setPaused(false)
        billingManager.refreshPurchases()
    }

    fun stepSimulation(dtSeconds: Float) {
        val state = _uiState.value
        if (appInBackground || state.isPaused ||
            state.screen == AppScreen.SETTINGS ||
            state.screen == AppScreen.LEVEL_SELECT ||
            state.screen == AppScreen.STORE ||
            state.screen == AppScreen.WORLDS
        ) {
            return
        }

        val events = simulation.step(dtSeconds, reducedMotion = state.settings.reducedMotion)
        frameTickState.longValue = frameTickState.longValue + 1L

        if (state.screen == AppScreen.GAME && state.onboardingStep == 1) {
            onboardingTimer += dtSeconds
            if (onboardingTimer >= 2.2f) {
                onboardingTimer = 0f
                simulation.computeHint()
                _uiState.update { it.copy(onboardingStep = 2) }
            }
        }

        if (events.isNotEmpty()) {
            handleSimulationEvents(events)
        }

        musicSyncTimer += dtSeconds
        if (musicSyncTimer >= 0.16f) {
            musicSyncTimer = 0f
            syncMusicContext()
        }
    }

    private fun syncMusicContext() {
        val state = _uiState.value
        val isSubdued = !state.showSoundSanctuary &&
            state.screen != AppScreen.WORLDS &&
            (state.screen != AppScreen.GAME || state.isPaused)
        audioEngine.updateMusicContext(
            MusicContext(
                theme = state.activeTheme,
                gameWorld = state.settings.gameWorld,
                bloomProgress = simulation.bloomProgressRatio,
                pondActivity = simulation.currentMusicActivity,
                harmonicTension = simulation.currentMusicTension,
                isCelebration = state.completion != null,
                isSubdued = isSubdued
            )
        )
        val liveChord = audioEngine.currentChordName
        val liveKey = audioEngine.currentKeyLabel
        if (state.currentChordName != liveChord || state.currentKeyLabel != liveKey) {
            _uiState.update {
                it.copy(currentChordName = liveChord, currentKeyLabel = liveKey)
            }
        }
    }

    private fun handleSimulationEvents(events: List<SimulationEvent>) {
        val state = _uiState.value
        val hapticsOn = state.settings.hapticsEnabled

        for (event in events) {
            when (event) {
                is SimulationEvent.RippleCreated -> {
                    audioEngine.playWaterTap(event.x, event.y, event.power)
                    if (event.power > 0.45f) {
                        haptics.gentleBloom(hapticsOn)
                    } else {
                        haptics.gentleRipple(hapticsOn)
                    }
                }
                is SimulationEvent.SeedNudged -> {
                    if (event.intensity > 0.35f) {
                        audioEngine.playSeedNudge(event.intensity)
                    }
                }
                is SimulationEvent.FlowerBloomed -> {
                    audioEngine.playFlowerBloom(event.flowerIndex, event.harmonicChain)
                    if (event.harmonicChain >= 2) {
                        haptics.harmonicBloom(hapticsOn)
                    } else {
                        haptics.gentleBloom(hapticsOn)
                    }
                    val bloomedCount = simulation.flowers.count { it.isBloomed }
                    val totalCount = simulation.flowers.size
                    _uiState.update {
                        it.copy(
                            bloomedFlowerCount = bloomedCount,
                            totalFlowerCount = totalCount
                        )
                    }
                    if (event.harmonicChain >= 2) {
                        viewModelScope.launch { repository.recordHarmonicBloom() }
                        val comboLabel = worldStyleFor(state.settings.gameWorld).copy.harmonicComboLabel
                        showHarmonicBanner("$comboLabel ×${event.harmonicChain}")
                    }
                    syncMusicContext()
                }
                is SimulationEvent.GlowPlantPulsed -> {
                    audioEngine.playSeedNudge(0.45f)
                }
                is SimulationEvent.BellChimed -> {
                    audioEngine.playResonanceBell(event.x, event.pitchIndex)
                    haptics.gentleRipple(hapticsOn)
                }
                is SimulationEvent.SoftRaindrop -> {
                    audioEngine.playSoftRaindrop(event.x)
                }
                is SimulationEvent.KoiInteracted -> {
                    audioEngine.playKoiInteract(event.x, event.variant, event.isPlayful)
                    if (event.isPlayful) {
                        haptics.creatureGreeting(hapticsOn)
                    }
                }
                is SimulationEvent.DragonflyFluttered -> {
                    audioEngine.playDragonflyFlutter(event.x)
                    haptics.creatureGreeting(hapticsOn)
                }
                is SimulationEvent.LevelCompleted -> {
                    audioEngine.playLevelComplete()
                    haptics.harmonicBloom(hapticsOn)
                    onLevelCompleted(event.ripplesUsed, event.petalsEarned, event.maxHarmonicChain)
                    syncMusicContext()
                }
            }
        }
    }

    private fun showHarmonicBanner(message: String) {
        harmonicBannerJob?.cancel()
        _uiState.update { it.copy(harmonicBannerText = message) }
        harmonicBannerJob = viewModelScope.launch {
            delay(1850L)
            _uiState.update { it.copy(harmonicBannerText = null) }
        }
    }

    private fun onLevelCompleted(ripplesUsed: Int, petalsEarned: Int, maxHarmonicChain: Int) {
        val state = _uiState.value
        if (state.mode == GameMode.PUZZLE) {
            val levelId = state.activeLevelId
            viewModelScope.launch {
                repository.recordLevelCompletion(levelId, petalsEarned)
                if (levelId == 1 && !state.progress.onboardingCompleted) {
                    repository.markOnboardingCompleted()
                }
            }
            val nextId = levelId + 1
            val hasNext = levelId < LevelCatalog.levels.size
            val nextRequiresUnlock = hasNext && !state.entitlements.isLevelUnlockedByPurchase(nextId)
            _uiState.update {
                it.copy(
                    onboardingStep = 0,
                    showHintBanner = false,
                    completion = CompletionResult(
                        ripplesUsed = ripplesUsed,
                        recommendedRipples = it.recommendedRipples,
                        petalsEarned = petalsEarned,
                        isEndless = false,
                        isDaily = false,
                        stageOrLevelNumber = levelId,
                        hasNextLevel = hasNext,
                        nextRequiresUnlock = nextRequiresUnlock,
                        maxHarmonicChain = maxHarmonicChain
                    )
                )
            }
        } else if (state.mode == GameMode.DAILY_POND) {
            val todayKey = DailyPondGenerator.todayKey()
            viewModelScope.launch {
                repository.recordDailyPondCompleted(todayKey)
            }
            _uiState.update {
                it.copy(
                    todayDailyKey = todayKey,
                    showHintBanner = false,
                    completion = CompletionResult(
                        ripplesUsed = ripplesUsed,
                        recommendedRipples = it.recommendedRipples,
                        petalsEarned = petalsEarned,
                        isEndless = false,
                        isDaily = true,
                        stageOrLevelNumber = it.progress.totalDailyBlooms +
                            if (it.progress.lastCompletedDailyKey == todayKey) 0 else 1,
                        hasNextLevel = false,
                        nextRequiresUnlock = false,
                        maxHarmonicChain = maxHarmonicChain
                    )
                )
            }
        } else if (state.mode == GameMode.ENDLESS) {
            val stage = state.endlessStage
            viewModelScope.launch {
                repository.recordEndlessStageCompleted(stage)
            }
            _uiState.update {
                it.copy(
                    showHintBanner = false,
                    completion = CompletionResult(
                        ripplesUsed = ripplesUsed,
                        recommendedRipples = it.recommendedRipples,
                        petalsEarned = petalsEarned,
                        isEndless = true,
                        isDaily = false,
                        stageOrLevelNumber = stage,
                        hasNextLevel = true,
                        nextRequiresUnlock = false,
                        maxHarmonicChain = maxHarmonicChain
                    )
                )
            }
        }
    }

    // ==================== NAVIGATION ====================

    fun navigateHome() {
        audioEngine.playUiTap()
        simulation.softRainEnabled = false
        simulation.loadHomeBackdropPond()
        _uiState.update {
            val homeTheme = if (it.entitlements.isThemeOwned(it.settings.preferredTheme)) {
                it.settings.preferredTheme
            } else {
                PondTheme.TWILIGHT
            }
            it.copy(
                screen = AppScreen.HOME,
                activeTheme = homeTheme,
                isPaused = false,
                softRainEnabled = false,
                harmonicBannerText = null,
                completion = null,
                showHintBanner = false,
                onboardingStep = 0
            )
        }
        syncMusicContext()
    }

    fun openLevelSelect() {
        audioEngine.playUiTap()
        _uiState.update {
            it.copy(
                screen = AppScreen.LEVEL_SELECT,
                isPaused = false,
                completion = null
            )
        }
        syncMusicContext()
    }

    fun openWorldsHub(fromScreen: AppScreen = _uiState.value.screen) {
        if (!GameWorld.ENABLE_EXTRA_WORLDS) return
        audioEngine.playUiTap()
        _uiState.update {
            it.copy(
                screen = AppScreen.WORLDS,
                returnScreenFromWorlds = if (fromScreen == AppScreen.WORLDS) AppScreen.HOME else fromScreen,
                isPaused = false,
                showJournalSheet = false,
                showSoundSanctuary = false
            )
        }
        syncMusicContext()
    }

    fun closeWorldsHub() {
        audioEngine.playUiTap()
        val target = _uiState.value.returnScreenFromWorlds
        _uiState.update { it.copy(screen = target) }
        syncMusicContext()
    }

    fun selectGameWorld(world: GameWorld) {
        val targetWorld = if (GameWorld.ENABLE_EXTRA_WORLDS) world else GameWorld.CLASSIC_GARDEN
        val updatedSettings = _uiState.value.settings.copy(gameWorld = targetWorld)
        audioEngine.updateSettings(updatedSettings)
        _uiState.update { it.copy(settings = updatedSettings) }
        syncMusicContext()
        if (GameWorld.ENABLE_EXTRA_WORLDS) {
            audioEngine.playWorldThemePreview(targetWorld)
        }
        viewModelScope.launch {
            repository.updateSettings { it.copy(gameWorld = targetWorld) }
        }
    }

    fun cycleGameWorld() {
        if (!GameWorld.ENABLE_EXTRA_WORLDS) return
        val current = _uiState.value.settings.gameWorld
        val all = GameWorld.entries
        val next = all[(all.indexOf(current) + 1) % all.size]
        selectGameWorld(next)
    }

    fun openJournal() {
        audioEngine.playUiTap()
        _uiState.update { it.copy(showJournalSheet = true, showSoundSanctuary = false) }
    }

    fun closeJournal() {
        audioEngine.playUiTap()
        _uiState.update { it.copy(showJournalSheet = false) }
    }

    fun openSoundSanctuary() {
        audioEngine.playUiTap()
        _uiState.update {
            it.copy(
                showSoundSanctuary = true,
                showJournalSheet = false,
                currentChordName = audioEngine.currentChordName,
                currentKeyLabel = audioEngine.currentKeyLabel
            )
        }
        syncMusicContext()
    }

    fun closeSoundSanctuary() {
        audioEngine.playUiTap()
        _uiState.update { it.copy(showSoundSanctuary = false) }
        syncMusicContext()
    }

    fun dismissBootAudioNotice(fromUserTap: Boolean = false) {
        if (!_uiState.value.showBootAudioNotice) return
        if (fromUserTap) {
            audioEngine.playUiTap()
        }
        _uiState.update { it.copy(showBootAudioNotice = false) }
    }

    fun previewHarmonyChord() {
        audioEngine.playEnsemblePreview()
    }

    fun openSettings(fromScreen: AppScreen) {
        audioEngine.playUiTap()
        _uiState.update {
            it.copy(
                screen = AppScreen.SETTINGS,
                returnScreenFromSettings = fromScreen,
                isPaused = false,
                showJournalSheet = false
            )
        }
        syncMusicContext()
    }

    fun closeSettings() {
        audioEngine.playUiTap()
        val target = _uiState.value.returnScreenFromSettings
        _uiState.update { state ->
            val updated = state.copy(screen = target)
            updated.copy(
                activeTheme = resolveActiveTheme(
                    state = updated,
                    settings = updated.settings,
                    progress = updated.progress,
                    entitlements = updated.entitlements
                )
            )
        }
        syncMusicContext()
    }

    fun openStore(fromScreen: AppScreen = _uiState.value.screen) {
        audioEngine.playUiTap()
        billingManager.clearStatusMessage()
        _uiState.update {
            it.copy(
                screen = AppScreen.STORE,
                returnScreenFromStore = if (fromScreen == AppScreen.STORE) AppScreen.HOME else fromScreen,
                isPaused = false,
                showJournalSheet = false
            )
        }
        syncMusicContext()
    }

    fun closeStore() {
        audioEngine.playUiTap()
        billingManager.clearStatusMessage()
        val target = _uiState.value.returnScreenFromStore
        _uiState.update { state ->
            val updated = state.copy(screen = target)
            updated.copy(
                activeTheme = resolveActiveTheme(
                    state = updated,
                    settings = updated.settings,
                    progress = updated.progress,
                    entitlements = updated.entitlements
                )
            )
        }
        syncMusicContext()
    }

    fun continueJourney() {
        val state = _uiState.value
        val maxFree = Entitlements.FREE_PUZZLE_CHAPTER_MAX_LEVEL
        val targetLevel = state.progress.currentLevel.coerceIn(1, LevelCatalog.levels.size)
        if (!state.entitlements.isLevelUnlockedByPurchase(targetLevel)) {
            startPuzzleLevel(maxFree)
        } else {
            startPuzzleLevel(targetLevel)
        }
    }

    fun startPuzzleLevel(levelId: Int) {
        val state = _uiState.value
        val requiresPurchase = levelId > Entitlements.FREE_PUZZLE_CHAPTER_MAX_LEVEL
        if (requiresPurchase && (!state.isIntegrityTrusted || !state.entitlements.isLevelUnlockedByPurchase(levelId))) {
            openStore(state.screen)
            return
        }

        audioEngine.playUiTap()
        simulation.softRainEnabled = false
        val def = LevelCatalog.getLevel(levelId)
        simulation.loadLevel(def, GameMode.PUZZLE)
        viewModelScope.launch {
            repository.setCurrentLevel(def.id)
        }

        val startOnboarding = def.id == 1 && !state.progress.onboardingCompleted
        onboardingTimer = 0f

        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                mode = GameMode.PUZZLE,
                activeTheme = resolveGameplayTheme(def.theme, it.settings, it.entitlements),
                activeLevelId = def.id,
                activeLevelTitle = def.title,
                activeLevelTip = def.hintMessage,
                rippleCount = 0,
                recommendedRipples = def.recommendedRipples,
                bloomedFlowerCount = 0,
                totalFlowerCount = def.flowers.size,
                canUndo = false,
                isPaused = false,
                softRainEnabled = false,
                harmonicBannerText = null,
                completion = null,
                showHintBanner = false,
                onboardingStep = if (startOnboarding) 1 else 0
            )
        }
        syncMusicContext()
    }

    fun startDailyPond() {
        audioEngine.playUiTap()
        simulation.softRainEnabled = false
        val todayKey = DailyPondGenerator.todayKey()
        val def = DailyPondGenerator.generateForDateKey(todayKey)
        simulation.loadLevel(def, GameMode.DAILY_POND)
        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                mode = GameMode.DAILY_POND,
                activeTheme = resolveGameplayTheme(def.theme, it.settings, it.entitlements),
                activeLevelTitle = def.title,
                activeLevelTip = "Hold briefly for a deeper swell, or chime a golden bell.",
                todayDailyKey = todayKey,
                rippleCount = 0,
                recommendedRipples = def.recommendedRipples,
                bloomedFlowerCount = 0,
                totalFlowerCount = def.flowers.size,
                canUndo = false,
                isPaused = false,
                softRainEnabled = false,
                harmonicBannerText = null,
                completion = null,
                showHintBanner = false,
                onboardingStep = 0
            )
        }
        syncMusicContext()
    }

    fun startFreePond() {
        audioEngine.playUiTap()
        simulation.softRainEnabled = false
        simulation.loadFreePond()
        _uiState.update {
            val chosenTheme = if (it.entitlements.isThemeOwned(it.progress.freePondTheme)) {
                it.progress.freePondTheme
            } else {
                PondTheme.MORNING
            }
            it.copy(
                screen = AppScreen.GAME,
                mode = GameMode.FREE_POND,
                activeTheme = chosenTheme,
                activeLevelTitle = "Free Pond",
                activeLevelTip = null,
                rippleCount = 0,
                recommendedRipples = 0,
                bloomedFlowerCount = 0,
                totalFlowerCount = simulation.flowers.size,
                canUndo = false,
                isPaused = false,
                freePondTool = FreePondTool.RIPPLE,
                softRainEnabled = false,
                harmonicBannerText = null,
                completion = null,
                showHintBanner = false,
                onboardingStep = 0
            )
        }
        syncMusicContext()
    }

    fun startEndlessGarden(stage: Int = (_uiState.value.progress.highestEndlessStage + 1).coerceAtLeast(1)) {
        val state = _uiState.value
        if (!state.entitlements.hasFullGarden) {
            openStore(state.screen)
            return
        }

        audioEngine.playUiTap()
        simulation.softRainEnabled = false
        val def = EndlessGenerator.generateStage(stage)
        simulation.loadLevel(def, GameMode.ENDLESS)
        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                mode = GameMode.ENDLESS,
                activeTheme = resolveGameplayTheme(def.theme, it.settings, it.entitlements),
                endlessStage = stage,
                activeLevelTitle = def.title,
                activeLevelTip = null,
                rippleCount = 0,
                recommendedRipples = def.recommendedRipples,
                bloomedFlowerCount = 0,
                totalFlowerCount = def.flowers.size,
                canUndo = false,
                isPaused = false,
                softRainEnabled = false,
                harmonicBannerText = null,
                completion = null,
                showHintBanner = false,
                onboardingStep = 0
            )
        }
        syncMusicContext()
    }

    // ==================== STORE / BILLING ====================

    fun purchaseProduct(activity: Activity?, product: StoreProduct) {
        audioEngine.playUiTap()
        if (activity == null) return
        billingManager.launchPurchase(activity, product)
    }

    fun restorePurchases() {
        audioEngine.playUiTap()
        billingManager.restorePurchases()
    }

    fun dismissBillingMessage() {
        billingManager.clearStatusMessage()
    }

    fun toggleDebugPreviewProduct(product: StoreProduct, enabled: Boolean) {
        if (!BuildConfig.DEBUG) return
        audioEngine.playUiTap()
        viewModelScope.launch {
            repository.setDebugPreviewProduct(product.productId, enabled)
            if (!enabled) {
                sanitizeSettingsForEntitlements(
                    Entitlements(ownedProductIds = _uiState.value.entitlements.ownedProductIds - product.productId)
                )
            }
        }
    }

    fun clearDebugPreviewProducts() {
        if (!BuildConfig.DEBUG) return
        audioEngine.playUiTap()
        viewModelScope.launch {
            repository.clearDebugPreviewProducts()
            val remaining = _uiState.value.entitlements.ownedProductIds - _uiState.value.debugPreviewProductIds
            sanitizeSettingsForEntitlements(Entitlements(ownedProductIds = remaining))
        }
    }

    private suspend fun sanitizeSettingsForEntitlements(entitlements: Entitlements) {
        repository.updateSettings { current ->
            current.copy(
                preferredTheme = if (entitlements.isThemeOwned(current.preferredTheme)) current.preferredTheme else PondTheme.TWILIGHT,
                koiStyle = if (entitlements.isKoiStyleOwned(current.koiStyle)) current.koiStyle else KoiStyle.CLASSIC_POND,
                soundscapeStyle = if (entitlements.isSoundscapeOwned(current.soundscapeStyle)) current.soundscapeStyle else SoundscapeStyle.TRANQUIL_POND
            )
        }
    }

    // ==================== GAME INTERACTIONS ====================

    fun onPondTapped(pondX: Float, pondY: Float, power: Float = 0f) {
        val state = _uiState.value

        if (state.screen == AppScreen.HOME) {
            simulation.spawnRipple(pondX, pondY, countTowardScore = false, power = power)
            return
        }

        if (state.isPaused || state.completion != null) return

        if (state.mode == GameMode.FREE_POND) {
            when (state.freePondTool) {
                FreePondTool.RIPPLE -> simulation.spawnRipple(pondX, pondY, countTowardScore = false, power = power)
                FreePondTool.SEED -> {
                    simulation.placeFreePondSeed(pondX, pondY)
                    haptics.gentleRipple(state.settings.hapticsEnabled)
                }
                FreePondTool.FLOWER -> {
                    simulation.placeFreePondFlower(pondX, pondY)
                    haptics.gentleRipple(state.settings.hapticsEnabled)
                }
                FreePondTool.STONE -> {
                    simulation.placeFreePondStone(pondX, pondY)
                    haptics.gentleRipple(state.settings.hapticsEnabled)
                }
                FreePondTool.CURRENT -> {
                    simulation.placeFreePondCurrent(pondX, pondY)
                    haptics.gentleRipple(state.settings.hapticsEnabled)
                }
                FreePondTool.EDDY -> {
                    simulation.placeFreePondEddy(pondX, pondY)
                    haptics.gentleRipple(state.settings.hapticsEnabled)
                }
                FreePondTool.GLOW_PLANT -> {
                    simulation.placeFreePondGlowPlant(pondX, pondY)
                    haptics.gentleRipple(state.settings.hapticsEnabled)
                }
                FreePondTool.BELL -> {
                    simulation.placeFreePondBell(pondX, pondY)
                    haptics.gentleRipple(state.settings.hapticsEnabled)
                }
            }
            return
        }

        simulation.spawnRipple(pondX, pondY, countTowardScore = true, power = power)

        var nextOnboarding = state.onboardingStep
        if (state.onboardingStep == 1 || state.onboardingStep == 2) {
            nextOnboarding = 3
            viewModelScope.launch { repository.markOnboardingCompleted() }
        } else if (state.onboardingStep == 3) {
            nextOnboarding = 0
        }

        _uiState.update {
            it.copy(
                rippleCount = simulation.rippleCount,
                canUndo = simulation.canUndo,
                showHintBanner = false,
                activeLevelTip = null,
                onboardingStep = nextOnboarding
            )
        }
    }

    fun onPondSkimmed(pondX: Float, pondY: Float) {
        val state = _uiState.value
        val canSkim = state.screen == AppScreen.HOME ||
            (state.screen == AppScreen.GAME &&
                state.mode == GameMode.FREE_POND &&
                state.freePondTool == FreePondTool.RIPPLE &&
                !state.isPaused)
        if (!canSkim) return
        simulation.spawnSkimRipple(pondX, pondY)
        audioEngine.playWaterSkim(pondX, pondY)
    }

    fun onPondTouchContact(@Suppress("UNUSED_PARAMETER") pondX: Float, @Suppress("UNUSED_PARAMETER") pondY: Float) {
        val state = _uiState.value
        if (state.isPaused || state.completion != null) return
        haptics.gentleTapDown(state.settings.hapticsEnabled)
    }

    fun onPondChargePeak(pondX: Float) {
        val state = _uiState.value
        if (state.isPaused || state.completion != null) return
        audioEngine.playChargeReadyCue(pondX)
        haptics.chargeReadyPulse(state.settings.hapticsEnabled)
    }

    fun undoRipple() {
        if (simulation.undoLastRipple()) {
            audioEngine.playUiTap()
            _uiState.update {
                it.copy(
                    rippleCount = simulation.rippleCount,
                    bloomedFlowerCount = simulation.flowers.count { f -> f.isBloomed },
                    canUndo = simulation.canUndo,
                    completion = null
                )
            }
            syncMusicContext()
        }
    }

    fun resetCurrentPond() {
        audioEngine.playUiTap()
        simulation.resetCurrentLevel()
        _uiState.update {
            it.copy(
                rippleCount = 0,
                bloomedFlowerCount = 0,
                totalFlowerCount = simulation.flowers.size,
                canUndo = false,
                isPaused = false,
                harmonicBannerText = null,
                completion = null,
                showHintBanner = false
            )
        }
        syncMusicContext()
    }

    fun requestHint() {
        audioEngine.playUiTap()
        val hint = simulation.computeHint()
        if (hint != null) {
            _uiState.update { it.copy(showHintBanner = true) }
        }
    }

    fun togglePause() {
        audioEngine.playUiTap()
        _uiState.update { it.copy(isPaused = !it.isPaused) }
        syncMusicContext()
    }

    fun nextLevelOrStage() {
        val state = _uiState.value
        if (state.mode == GameMode.ENDLESS) {
            startEndlessGarden(state.endlessStage + 1)
        } else {
            val nextId = (state.activeLevelId + 1).coerceAtMost(LevelCatalog.levels.size)
            if (!state.entitlements.isLevelUnlockedByPurchase(nextId)) {
                openStore(AppScreen.LEVEL_SELECT)
            } else {
                startPuzzleLevel(nextId)
            }
        }
    }

    // ==================== FREE POND SANDBOX ====================

    fun selectFreePondTool(tool: FreePondTool) {
        audioEngine.playUiTap()
        _uiState.update { it.copy(freePondTool = tool) }
    }

    fun toggleFreePondSoftRain() {
        audioEngine.playUiTap()
        val next = !simulation.softRainEnabled
        simulation.softRainEnabled = next
        _uiState.update { it.copy(softRainEnabled = next) }
    }

    fun cycleFreePondTheme() {
        audioEngine.playUiTap()
        val state = _uiState.value
        val ownedThemes = PondTheme.entries.filter { state.entitlements.isThemeOwned(it) }
        val next = ownedThemes[(ownedThemes.indexOf(state.activeTheme) + 1).mod(ownedThemes.size)]
        _uiState.update { it.copy(activeTheme = next) }
        syncMusicContext()
        viewModelScope.launch { repository.setFreePondTheme(next) }
    }

    fun cycleHomeTheme() {
        audioEngine.playUiTap()
        val state = _uiState.value
        val ownedThemes = PondTheme.entries.filter { state.entitlements.isThemeOwned(it) }
        val next = ownedThemes[(ownedThemes.indexOf(state.settings.preferredTheme) + 1).mod(ownedThemes.size)]
        _uiState.update { it.copy(activeTheme = next) }
        syncMusicContext()
        viewModelScope.launch {
            repository.updateSettings { it.copy(preferredTheme = next) }
            if (next.isSeasonal) {
                repository.setFreePondTheme(next)
            }
        }
    }

    // ==================== SETTINGS ====================

    fun setAudioMode(mode: AudioMode) {
        audioEngine.playUiTap()
        viewModelScope.launch { repository.updateSettings { it.copy(audioMode = mode) } }
    }

    fun previewMusicVolume(v: Float) {
        val clamped = v.coerceIn(0f, 1f)
        val updated = _uiState.value.settings.copy(musicVolume = clamped)
        audioEngine.updateSettings(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun previewSfxVolume(v: Float) {
        val clamped = v.coerceIn(0f, 1f)
        val updated = _uiState.value.settings.copy(sfxVolume = clamped)
        audioEngine.updateSettings(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun previewAmbientVolume(v: Float) {
        val clamped = v.coerceIn(0f, 1f)
        val updated = _uiState.value.settings.copy(ambientVolume = clamped)
        audioEngine.updateSettings(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun commitVolumeSettings() {
        val current = _uiState.value.settings
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    musicVolume = current.musicVolume,
                    sfxVolume = current.sfxVolume,
                    ambientVolume = current.ambientVolume
                )
            }
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        audioEngine.playUiTap()
        if (enabled) {
            haptics.gentleRipple(true)
        }
        viewModelScope.launch { repository.updateSettings { it.copy(hapticsEnabled = enabled) } }
    }

    fun setReducedMotion(enabled: Boolean) {
        audioEngine.playUiTap()
        viewModelScope.launch { repository.updateSettings { it.copy(reducedMotion = enabled) } }
    }

    fun setHighContrast(enabled: Boolean) {
        audioEngine.playUiTap()
        viewModelScope.launch { repository.updateSettings { it.copy(highContrast = enabled) } }
    }

    fun setBatterySaver30Fps(enabled: Boolean) {
        audioEngine.playUiTap()
        viewModelScope.launch { repository.updateSettings { it.copy(batterySaver30Fps = enabled) } }
    }

    fun setPreferredTheme(theme: PondTheme) {
        if (!_uiState.value.entitlements.isThemeOwned(theme)) {
            openStore(AppScreen.SETTINGS)
            return
        }
        audioEngine.playUiTap()
        viewModelScope.launch {
            repository.updateSettings { it.copy(preferredTheme = theme) }
            if (theme.isSeasonal) {
                repository.setFreePondTheme(theme)
            }
        }
    }

    private fun resolveGameplayTheme(
        levelDefaultTheme: PondTheme,
        settings: UserSettings,
        entitlements: Entitlements
    ): PondTheme {
        val preferred = settings.preferredTheme
        return if (preferred.isSeasonal && entitlements.isThemeOwned(preferred)) {
            preferred
        } else {
            levelDefaultTheme
        }
    }

    private fun resolveActiveTheme(
        state: RippleGardenUiState,
        settings: UserSettings,
        progress: GameProgress,
        entitlements: Entitlements
    ): PondTheme {
        val effectiveScreen = when (state.screen) {
            AppScreen.SETTINGS -> state.returnScreenFromSettings
            AppScreen.STORE -> state.returnScreenFromStore
            AppScreen.WORLDS -> state.returnScreenFromWorlds
            else -> state.screen
        }
        return when (effectiveScreen) {
            AppScreen.HOME -> {
                if (entitlements.isThemeOwned(settings.preferredTheme)) {
                    settings.preferredTheme
                } else {
                    PondTheme.TWILIGHT
                }
            }
            AppScreen.GAME -> {
                if (state.mode == GameMode.FREE_POND) {
                    if (entitlements.isThemeOwned(progress.freePondTheme)) {
                        progress.freePondTheme
                    } else {
                        PondTheme.MORNING
                    }
                } else {
                    val baseTheme = simulation.currentLevelDef?.theme ?: PondTheme.MORNING
                    resolveGameplayTheme(baseTheme, settings, entitlements)
                }
            }
            else -> state.activeTheme
        }
    }

    fun setFlowerStyle(style: FlowerStyle) {
        if (_uiState.value.progress.totalPetals < style.unlockPetalsRequired) return
        audioEngine.playUiTap()
        viewModelScope.launch { repository.updateSettings { it.copy(flowerStyle = style) } }
    }

    fun setParticleStyle(style: ParticleStyle) {
        if (_uiState.value.progress.totalPetals < style.unlockPetalsRequired) return
        audioEngine.playUiTap()
        viewModelScope.launch { repository.updateSettings { it.copy(particleStyle = style) } }
    }

    fun setKoiStyle(style: KoiStyle) {
        if (!_uiState.value.entitlements.isKoiStyleOwned(style)) {
            openStore(AppScreen.SETTINGS)
            return
        }
        audioEngine.playUiTap()
        viewModelScope.launch { repository.updateSettings { it.copy(koiStyle = style) } }
    }

    fun setSoundscapeStyle(style: SoundscapeStyle) {
        if (!_uiState.value.entitlements.isSoundscapeOwned(style)) {
            openStore(AppScreen.SETTINGS)
            return
        }
        val updated = _uiState.value.settings.copy(soundscapeStyle = style)
        audioEngine.updateSettings(updated)
        audioEngine.playEnsemblePreview(updated.acousticEnsemble)
        viewModelScope.launch { repository.updateSettings { it.copy(soundscapeStyle = style) } }
    }

    fun setAcousticEnsemble(ensemble: AcousticEnsemble) {
        val updated = _uiState.value.settings.copy(acousticEnsemble = ensemble)
        audioEngine.updateSettings(updated)
        audioEngine.playEnsemblePreview(ensemble)
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch { repository.updateSettings { it.copy(acousticEnsemble = ensemble) } }
    }

    fun resetProgress() {
        audioEngine.playUiTap()
        viewModelScope.launch { repository.resetProgressOnly() }
    }

    override fun onCleared() {
        super.onCleared()
        harmonicBannerJob?.cancel()
        audioEngine.stop()
        billingManager.endConnection()
    }
}
