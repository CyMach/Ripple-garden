package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.HapticFeedbackHelper
import com.example.audio.PondAudioEngine
import com.example.data.EndlessGenerator
import com.example.data.GameRepository
import com.example.data.LevelCatalog
import com.example.engine.PondSimulation
import com.example.model.AudioMode
import com.example.model.FlowerStyle
import com.example.model.FreePondTool
import com.example.model.GameMode
import com.example.model.GameProgress
import com.example.model.ParticleStyle
import com.example.model.PondTheme
import com.example.model.SimulationEvent
import com.example.model.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen {
    HOME,
    LEVEL_SELECT,
    GAME,
    SETTINGS
}

data class CompletionResult(
    val ripplesUsed: Int,
    val recommendedRipples: Int,
    val petalsEarned: Int,
    val isEndless: Boolean,
    val stageOrLevelNumber: Int,
    val hasNextLevel: Boolean
)

data class RippleGardenUiState(
    val screen: AppScreen = AppScreen.HOME,
    val returnScreenFromSettings: AppScreen = AppScreen.HOME,
    val mode: GameMode = GameMode.PUZZLE,
    val activeTheme: PondTheme = PondTheme.TWILIGHT,
    val activeLevelId: Int = 1,
    val activeLevelTitle: String = "First Ripple",
    val endlessStage: Int = 1,
    val rippleCount: Int = 0,
    val recommendedRipples: Int = 2,
    val canUndo: Boolean = false,
    val isPaused: Boolean = false,
    val freePondTool: FreePondTool = FreePondTool.RIPPLE,
    val onboardingStep: Int = 0, // 0=hidden, 1..3 active
    val showHintBanner: Boolean = false,
    val completion: CompletionResult? = null,
    val progress: GameProgress = GameProgress(),
    val settings: UserSettings = UserSettings()
)

class RippleGardenViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GameRepository(application.applicationContext)
    val simulation = PondSimulation()
    private val audioEngine = PondAudioEngine()
    private val haptics = HapticFeedbackHelper(application.applicationContext)

    private val _uiState = MutableStateFlow(RippleGardenUiState())
    val uiState: StateFlow<RippleGardenUiState> = _uiState.asStateFlow()

    private val _frameTick = MutableStateFlow(0L)
    val frameTick: StateFlow<Long> = _frameTick.asStateFlow()

    private var onboardingTimer = 0f
    private var appInBackground = false

    init {
        simulation.loadHomeBackdropPond()
        audioEngine.start()

        viewModelScope.launch {
            repository.progressFlow.collect { progress ->
                _uiState.update { state ->
                    val theme = when (state.screen) {
                        AppScreen.HOME -> state.settings.preferredTheme
                        AppScreen.GAME -> if (state.mode == GameMode.FREE_POND) progress.freePondTheme else state.activeTheme
                        else -> state.activeTheme
                    }
                    state.copy(progress = progress, activeTheme = theme)
                }
            }
        }

        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                audioEngine.updateSettings(settings)
                _uiState.update { state ->
                    val theme = if (state.screen == AppScreen.HOME) settings.preferredTheme else state.activeTheme
                    state.copy(settings = settings, activeTheme = theme)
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
    }

    fun stepSimulation(dtSeconds: Float) {
        val state = _uiState.value
        if (appInBackground || state.isPaused || state.screen == AppScreen.SETTINGS || state.screen == AppScreen.LEVEL_SELECT) {
            return
        }

        val events = simulation.step(dtSeconds, reducedMotion = state.settings.reducedMotion)
        _frameTick.value = _frameTick.value + 1L

        // Gentle auto-progression from onboarding step 1 -> step 2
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
    }

    private fun handleSimulationEvents(events: List<SimulationEvent>) {
        val state = _uiState.value
        val hapticsOn = state.settings.hapticsEnabled

        for (event in events) {
            when (event) {
                is SimulationEvent.RippleCreated -> {
                    audioEngine.playWaterTap(event.x, event.y)
                    haptics.gentleRipple(hapticsOn)
                }
                is SimulationEvent.SeedNudged -> {
                    if (event.intensity > 0.35f) {
                        audioEngine.playSeedNudge(event.intensity)
                    }
                }
                is SimulationEvent.FlowerBloomed -> {
                    audioEngine.playFlowerBloom(event.flowerIndex)
                    haptics.gentleBloom(hapticsOn)
                }
                is SimulationEvent.GlowPlantPulsed -> {
                    audioEngine.playSeedNudge(0.45f)
                }
                is SimulationEvent.LevelCompleted -> {
                    audioEngine.playLevelComplete()
                    haptics.gentleBloom(hapticsOn)
                    onLevelCompleted(event.ripplesUsed, event.petalsEarned)
                }
            }
        }
    }

    private fun onLevelCompleted(ripplesUsed: Int, petalsEarned: Int) {
        val state = _uiState.value
        if (state.mode == GameMode.PUZZLE) {
            val levelId = state.activeLevelId
            viewModelScope.launch {
                repository.recordLevelCompletion(levelId, petalsEarned)
                if (levelId == 1 && !state.progress.onboardingCompleted) {
                    repository.markOnboardingCompleted()
                }
            }
            _uiState.update {
                it.copy(
                    onboardingStep = 0,
                    showHintBanner = false,
                    completion = CompletionResult(
                        ripplesUsed = ripplesUsed,
                        recommendedRipples = it.recommendedRipples,
                        petalsEarned = petalsEarned,
                        isEndless = false,
                        stageOrLevelNumber = levelId,
                        hasNextLevel = levelId < LevelCatalog.levels.size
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
                        stageOrLevelNumber = stage,
                        hasNextLevel = true
                    )
                )
            }
        }
    }

    // ==================== NAVIGATION ====================

    fun navigateHome() {
        audioEngine.playUiTap()
        simulation.loadHomeBackdropPond()
        _uiState.update {
            it.copy(
                screen = AppScreen.HOME,
                activeTheme = it.settings.preferredTheme,
                isPaused = false,
                completion = null,
                showHintBanner = false,
                onboardingStep = 0
            )
        }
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
    }

    fun openSettings(fromScreen: AppScreen) {
        audioEngine.playUiTap()
        _uiState.update {
            it.copy(
                screen = AppScreen.SETTINGS,
                returnScreenFromSettings = fromScreen,
                isPaused = false
            )
        }
    }

    fun closeSettings() {
        audioEngine.playUiTap()
        val target = _uiState.value.returnScreenFromSettings
        _uiState.update { it.copy(screen = target) }
    }

    fun continueJourney() {
        val levelToStart = _uiState.value.progress.currentLevel.coerceIn(1, LevelCatalog.levels.size)
        startPuzzleLevel(levelToStart)
    }

    fun startPuzzleLevel(levelId: Int) {
        audioEngine.playUiTap()
        val def = LevelCatalog.getLevel(levelId)
        simulation.loadLevel(def, GameMode.PUZZLE)
        viewModelScope.launch {
            repository.setCurrentLevel(def.id)
        }

        val startOnboarding = def.id == 1 && !_uiState.value.progress.onboardingCompleted
        onboardingTimer = 0f

        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                mode = GameMode.PUZZLE,
                activeTheme = def.theme,
                activeLevelId = def.id,
                activeLevelTitle = def.title,
                rippleCount = 0,
                recommendedRipples = def.recommendedRipples,
                canUndo = false,
                isPaused = false,
                completion = null,
                showHintBanner = false,
                onboardingStep = if (startOnboarding) 1 else 0
            )
        }
    }

    fun startFreePond() {
        audioEngine.playUiTap()
        simulation.loadFreePond()
        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                mode = GameMode.FREE_POND,
                activeTheme = it.progress.freePondTheme,
                activeLevelTitle = "Free Pond",
                rippleCount = 0,
                recommendedRipples = 0,
                canUndo = false,
                isPaused = false,
                freePondTool = FreePondTool.RIPPLE,
                completion = null,
                showHintBanner = false,
                onboardingStep = 0
            )
        }
    }

    fun startEndlessGarden(stage: Int = (_uiState.value.progress.highestEndlessStage + 1).coerceAtLeast(1)) {
        audioEngine.playUiTap()
        val def = EndlessGenerator.generateStage(stage)
        simulation.loadLevel(def, GameMode.ENDLESS)
        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                mode = GameMode.ENDLESS,
                activeTheme = def.theme,
                endlessStage = stage,
                activeLevelTitle = def.title,
                rippleCount = 0,
                recommendedRipples = def.recommendedRipples,
                canUndo = false,
                isPaused = false,
                completion = null,
                showHintBanner = false,
                onboardingStep = 0
            )
        }
    }

    // ==================== GAME INTERACTIONS ====================

    fun onPondTapped(pondX: Float, pondY: Float) {
        val state = _uiState.value

        if (state.screen == AppScreen.HOME) {
            simulation.spawnRipple(pondX, pondY, countTowardScore = false)
            return
        }

        if (state.isPaused || state.completion != null) return

        if (state.mode == GameMode.FREE_POND) {
            when (state.freePondTool) {
                FreePondTool.RIPPLE -> simulation.spawnRipple(pondX, pondY, countTowardScore = false)
                FreePondTool.SEED -> simulation.placeFreePondSeed(pondX, pondY)
                FreePondTool.FLOWER -> simulation.placeFreePondFlower(pondX, pondY)
                FreePondTool.STONE -> simulation.placeFreePondStone(pondX, pondY)
                FreePondTool.CURRENT -> simulation.placeFreePondCurrent(pondX, pondY)
                FreePondTool.GLOW_PLANT -> simulation.placeFreePondGlowPlant(pondX, pondY)
            }
            return
        }

        // Puzzle or Endless tap
        simulation.spawnRipple(pondX, pondY, countTowardScore = true)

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

    fun undoRipple() {
        if (simulation.undoLastRipple()) {
            audioEngine.playUiTap()
            _uiState.update {
                it.copy(
                    rippleCount = simulation.rippleCount,
                    canUndo = simulation.canUndo,
                    completion = null
                )
            }
        }
    }

    fun resetCurrentPond() {
        audioEngine.playUiTap()
        simulation.resetCurrentLevel()
        _uiState.update {
            it.copy(
                rippleCount = 0,
                canUndo = false,
                isPaused = false,
                completion = null,
                showHintBanner = false
            )
        }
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
    }

    fun nextLevelOrStage() {
        val state = _uiState.value
        if (state.mode == GameMode.ENDLESS) {
            startEndlessGarden(state.endlessStage + 1)
        } else {
            val nextId = (state.activeLevelId + 1).coerceAtMost(LevelCatalog.levels.size)
            startPuzzleLevel(nextId)
        }
    }

    // ==================== FREE POND SANDBOX ====================

    fun selectFreePondTool(tool: FreePondTool) {
        audioEngine.playUiTap()
        _uiState.update { it.copy(freePondTool = tool) }
    }

    fun cycleFreePondTheme() {
        audioEngine.playUiTap()
        val themes = PondTheme.entries
        val next = themes[(themes.indexOf(_uiState.value.activeTheme) + 1) % themes.size]
        _uiState.update { it.copy(activeTheme = next) }
        viewModelScope.launch { repository.setFreePondTheme(next) }
    }

    fun cycleHomeTheme() {
        audioEngine.playUiTap()
        val themes = PondTheme.entries
        val next = themes[(themes.indexOf(_uiState.value.settings.preferredTheme) + 1) % themes.size]
        viewModelScope.launch {
            repository.updateSettings { it.copy(preferredTheme = next) }
        }
    }

    // ==================== SETTINGS ====================

    fun setAudioMode(mode: AudioMode) {
        audioEngine.playUiTap()
        viewModelScope.launch { repository.updateSettings { it.copy(audioMode = mode) } }
    }

    fun setMusicVolume(v: Float) {
        viewModelScope.launch { repository.updateSettings { it.copy(musicVolume = v) } }
    }

    fun setSfxVolume(v: Float) {
        viewModelScope.launch { repository.updateSettings { it.copy(sfxVolume = v) } }
    }

    fun setAmbientVolume(v: Float) {
        viewModelScope.launch { repository.updateSettings { it.copy(ambientVolume = v) } }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        audioEngine.playUiTap()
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
        audioEngine.playUiTap()
        viewModelScope.launch { repository.updateSettings { it.copy(preferredTheme = theme) } }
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

    fun resetProgress() {
        audioEngine.playUiTap()
        viewModelScope.launch { repository.resetProgressOnly() }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stop()
    }
}
