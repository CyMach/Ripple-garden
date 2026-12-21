package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.model.AcousticEnsemble
import com.example.model.AudioMode
import com.example.model.Entitlements
import com.example.model.FlowerStyle
import com.example.model.GameProgress
import com.example.model.GameWorld
import com.example.model.KoiStyle
import com.example.model.ParticleStyle
import com.example.model.PondTheme
import com.example.model.SoundscapeStyle
import com.example.model.UserSettings
import com.example.security.AppIntegrityGuard
import com.example.security.SecurityIntegrityHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.rippleGardenDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ripple_garden_local_store"
)

/**
 * Offline-first local persistence backed by Jetpack DataStore Preferences.
 * Persists puzzle progress, streaks, settings, seasonal customizations, and
 * HMAC-verified Google Play entitlements.
 */
class GameRepository(private val context: Context) {

    private val integrityReport = AppIntegrityGuard.evaluate(context)
    val isAppIntegrityTrusted: Boolean
        get() = integrityReport.isTrusted

    private val integrityHelper = SecurityIntegrityHelper(
        appPackageName = context.packageName,
        signingCertSha256 = integrityReport.primaryCertSha256
    )

    private object Keys {
        val COMPLETED_LEVELS = stringPreferencesKey("completed_levels_v1")
        val CURRENT_LEVEL = intPreferencesKey("current_level_v1")
        val HIGHEST_ENDLESS = intPreferencesKey("highest_endless_stage_v1")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done_v1")
        val FREE_POND_THEME = stringPreferencesKey("free_pond_theme_v1")
        val LAST_DAILY_KEY = stringPreferencesKey("last_daily_pond_key_v1")
        val TOTAL_DAILY_BLOOMS = intPreferencesKey("total_daily_blooms_v1")
        val DAILY_STREAK = intPreferencesKey("daily_streak_v1")
        val HARMONIC_BLOOMS = intPreferencesKey("harmonic_blooms_v1")

        // Legacy unsigned key (migrated once into signed envelope and cleared)
        val LEGACY_OWNED_PRODUCTS = stringSetPreferencesKey("owned_store_products_v1")
        // Tamper-evident HMAC-SHA256 signed entitlement envelope
        val SIGNED_ENTITLEMENTS = stringPreferencesKey("entitlements_signed_v2")
        val ENTITLEMENTS_MIGRATED = booleanPreferencesKey("entitlements_migrated_v2")
        val DEBUG_PREVIEW_PRODUCTS = stringSetPreferencesKey("debug_preview_products_v1")

        val GAME_WORLD = stringPreferencesKey("game_world_v1")
        val AUDIO_MODE = stringPreferencesKey("audio_mode_v1")
        val MUSIC_VOL = floatPreferencesKey("music_vol_v1")
        val SFX_VOL = floatPreferencesKey("sfx_vol_v1")
        val AMBIENT_VOL = floatPreferencesKey("ambient_vol_v1")
        val HAPTICS = booleanPreferencesKey("haptics_enabled_v1")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion_v1")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast_v1")
        val BATTERY_SAVER = booleanPreferencesKey("battery_saver_30fps_v1")
        val PREFERRED_THEME = stringPreferencesKey("preferred_theme_v1")
        val FLOWER_STYLE = stringPreferencesKey("flower_style_v1")
        val PARTICLE_STYLE = stringPreferencesKey("particle_style_v1")
        val KOI_STYLE = stringPreferencesKey("koi_style_v1")
        val SOUNDSCAPE_STYLE = stringPreferencesKey("soundscape_style_v1")
        val ACOUSTIC_ENSEMBLE = stringPreferencesKey("acoustic_ensemble_v1")
    }

    private val safeData: Flow<Preferences> = context.rippleGardenDataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }

    val progressFlow: Flow<GameProgress> = safeData.map { prefs ->
        val rawDateKey = prefs[Keys.LAST_DAILY_KEY].orEmpty()
        val safeDateKey = if (SecurityIntegrityHelper.isValidDateKey(rawDateKey)) rawDateKey else ""
        GameProgress(
            completedLevels = decodeCompletedLevels(prefs[Keys.COMPLETED_LEVELS]),
            currentLevel = (prefs[Keys.CURRENT_LEVEL] ?: 1).coerceIn(1, MAX_LEVEL_ID),
            highestEndlessStage = (prefs[Keys.HIGHEST_ENDLESS] ?: 0).coerceAtLeast(0),
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            freePondTheme = parseEnum(prefs[Keys.FREE_POND_THEME], PondTheme.MORNING),
            lastCompletedDailyKey = safeDateKey,
            totalDailyBlooms = (prefs[Keys.TOTAL_DAILY_BLOOMS] ?: 0).coerceAtLeast(0),
            dailyStreak = (prefs[Keys.DAILY_STREAK] ?: 0).coerceAtLeast(0),
            harmonicBloomsCount = (prefs[Keys.HARMONIC_BLOOMS] ?: 0).coerceAtLeast(0)
        )
    }

    val entitlementsFlow: Flow<Entitlements> = safeData.map { prefs ->
        if (!integrityReport.isTrusted) {
            return@map Entitlements(ownedProductIds = emptySet())
        }
        val verified = integrityHelper.verifyEntitlements(prefs[Keys.SIGNED_ENTITLEMENTS]) ?: emptySet()
        val debugPreview = if (BuildConfig.DEBUG) {
            SecurityIntegrityHelper.sanitizeProductIds(prefs[Keys.DEBUG_PREVIEW_PRODUCTS] ?: emptySet())
        } else {
            emptySet()
        }
        Entitlements(ownedProductIds = verified + debugPreview)
    }

    val debugPreviewProductsFlow: Flow<Set<String>> = safeData.map { prefs ->
        if (BuildConfig.DEBUG) {
            SecurityIntegrityHelper.sanitizeProductIds(prefs[Keys.DEBUG_PREVIEW_PRODUCTS] ?: emptySet())
        } else {
            emptySet()
        }
    }

    val settingsFlow: Flow<UserSettings> = safeData.map { prefs ->
        UserSettings(
            gameWorld = parseGameWorld(prefs[Keys.GAME_WORLD]),
            audioMode = parseEnum(prefs[Keys.AUDIO_MODE], AudioMode.MUSIC_AND_EFFECTS),
            musicVolume = (prefs[Keys.MUSIC_VOL] ?: 0.68f).coerceIn(0f, 1f),
            sfxVolume = (prefs[Keys.SFX_VOL] ?: 0.78f).coerceIn(0f, 1f),
            ambientVolume = (prefs[Keys.AMBIENT_VOL] ?: 0.58f).coerceIn(0f, 1f),
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            highContrast = prefs[Keys.HIGH_CONTRAST] ?: false,
            batterySaver30Fps = prefs[Keys.BATTERY_SAVER] ?: false,
            preferredTheme = parseEnum(prefs[Keys.PREFERRED_THEME], PondTheme.TWILIGHT),
            flowerStyle = parseEnum(prefs[Keys.FLOWER_STYLE], FlowerStyle.LOTUS),
            particleStyle = parseEnum(prefs[Keys.PARTICLE_STYLE], ParticleStyle.FIREFLIES),
            koiStyle = parseEnum(prefs[Keys.KOI_STYLE], KoiStyle.CLASSIC_POND),
            soundscapeStyle = parseEnum(prefs[Keys.SOUNDSCAPE_STYLE], SoundscapeStyle.TRANQUIL_POND),
            acousticEnsemble = parseEnum(prefs[Keys.ACOUSTIC_ENSEMBLE], AcousticEnsemble.FELT_PIANO)
        )
    }

    /**
     * One-time upgrade migration from legacy unsigned local entitlement cache to
     * HMAC-signed Keystore-backed envelope. Clears the legacy key immediately afterward.
     */
    suspend fun migrateLegacyEntitlementsIfNeeded() {
        if (!integrityReport.isTrusted) return
        context.rippleGardenDataStore.edit { prefs ->
            if (prefs[Keys.ENTITLEMENTS_MIGRATED] == true) return@edit
            val legacy = prefs[Keys.LEGACY_OWNED_PRODUCTS]
            if (!legacy.isNullOrEmpty() && prefs[Keys.SIGNED_ENTITLEMENTS].isNullOrBlank()) {
                val clean = SecurityIntegrityHelper.sanitizeProductIds(legacy)
                prefs[Keys.SIGNED_ENTITLEMENTS] = integrityHelper.signEntitlements(clean)
            }
            prefs.remove(Keys.LEGACY_OWNED_PRODUCTS)
            prefs[Keys.ENTITLEMENTS_MIGRATED] = true
        }
    }

    /**
     * Merges newly verified live purchases into the tamper-evident entitlement envelope.
     */
    suspend fun recordVerifiedPurchases(productIds: Set<String>) {
        if (!integrityReport.isTrusted) return
        val cleanNew = SecurityIntegrityHelper.sanitizeProductIds(productIds)
        if (cleanNew.isEmpty()) return
        context.rippleGardenDataStore.edit { prefs ->
            val existing = integrityHelper.verifyEntitlements(prefs[Keys.SIGNED_ENTITLEMENTS]) ?: emptySet()
            val merged = existing + cleanNew
            prefs[Keys.SIGNED_ENTITLEMENTS] = integrityHelper.signEntitlements(merged)
            prefs.remove(Keys.LEGACY_OWNED_PRODUCTS)
            prefs[Keys.ENTITLEMENTS_MIGRATED] = true
        }
    }

    /**
     * Reconciles the local entitlement envelope against an authoritative Play Store query result
     * (handles both restored purchases and refunds/revocations accurately).
     */
    suspend fun reconcileVerifiedPurchases(authoritativeProductIds: Set<String>) {
        if (!integrityReport.isTrusted) return
        val clean = SecurityIntegrityHelper.sanitizeProductIds(authoritativeProductIds)
        context.rippleGardenDataStore.edit { prefs ->
            prefs[Keys.SIGNED_ENTITLEMENTS] = integrityHelper.signEntitlements(clean)
            prefs.remove(Keys.LEGACY_OWNED_PRODUCTS)
            prefs[Keys.ENTITLEMENTS_MIGRATED] = true
        }
    }

    suspend fun setDebugPreviewProduct(productId: String, enabled: Boolean) {
        if (!BuildConfig.DEBUG) return
        if (!SecurityIntegrityHelper.isValidProductId(productId)) return
        context.rippleGardenDataStore.edit { prefs ->
            val current = SecurityIntegrityHelper.sanitizeProductIds(
                prefs[Keys.DEBUG_PREVIEW_PRODUCTS] ?: emptySet()
            )
            prefs[Keys.DEBUG_PREVIEW_PRODUCTS] = if (enabled) current + productId else current - productId
        }
    }

    suspend fun clearDebugPreviewProducts() {
        if (!BuildConfig.DEBUG) return
        context.rippleGardenDataStore.edit { prefs ->
            prefs.remove(Keys.DEBUG_PREVIEW_PRODUCTS)
        }
    }

    suspend fun recordLevelCompletion(levelId: Int, petalsEarned: Int) {
        if (levelId !in 1..MAX_LEVEL_ID) return
        val safePetals = petalsEarned.coerceIn(1, 3)
        context.rippleGardenDataStore.edit { prefs ->
            val currentMap = decodeCompletedLevels(prefs[Keys.COMPLETED_LEVELS]).toMutableMap()
            val prev = currentMap[levelId] ?: 0
            if (safePetals > prev) {
                currentMap[levelId] = safePetals
            }
            prefs[Keys.COMPLETED_LEVELS] = encodeCompletedLevels(currentMap)
            val nextLevel = (levelId + 1).coerceAtMost(MAX_LEVEL_ID)
            val savedCurrent = (prefs[Keys.CURRENT_LEVEL] ?: 1).coerceIn(1, MAX_LEVEL_ID)
            if (nextLevel > savedCurrent) {
                prefs[Keys.CURRENT_LEVEL] = nextLevel
            }
        }
    }

    suspend fun setCurrentLevel(levelId: Int) {
        context.rippleGardenDataStore.edit { prefs ->
            prefs[Keys.CURRENT_LEVEL] = levelId.coerceIn(1, MAX_LEVEL_ID)
        }
    }

    suspend fun recordEndlessStageCompleted(stageNumber: Int) {
        if (stageNumber <= 0) return
        context.rippleGardenDataStore.edit { prefs ->
            val prev = prefs[Keys.HIGHEST_ENDLESS] ?: 0
            if (stageNumber > prev) {
                prefs[Keys.HIGHEST_ENDLESS] = stageNumber
            }
        }
    }

    suspend fun recordDailyPondCompleted(dateKey: String) {
        if (!SecurityIntegrityHelper.isValidDateKey(dateKey)) return
        context.rippleGardenDataStore.edit { prefs ->
            val prevKey = prefs[Keys.LAST_DAILY_KEY] ?: ""
            if (prevKey != dateKey) {
                val expectedYesterday = DailyPondGenerator.yesterdayKey(dateKey)
                val prevStreak = (prefs[Keys.DAILY_STREAK] ?: 0).coerceAtLeast(0)
                val nextStreak = if (prevKey == expectedYesterday && prevStreak > 0) {
                    prevStreak + 1
                } else {
                    1
                }
                prefs[Keys.LAST_DAILY_KEY] = dateKey
                prefs[Keys.TOTAL_DAILY_BLOOMS] = (prefs[Keys.TOTAL_DAILY_BLOOMS] ?: 0) + 1
                prefs[Keys.DAILY_STREAK] = nextStreak
            }
        }
    }

    suspend fun recordHarmonicBloom() {
        context.rippleGardenDataStore.edit { prefs ->
            prefs[Keys.HARMONIC_BLOOMS] = (prefs[Keys.HARMONIC_BLOOMS] ?: 0) + 1
        }
    }

    suspend fun markOnboardingCompleted() {
        context.rippleGardenDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DONE] = true
        }
    }

    suspend fun setFreePondTheme(theme: PondTheme) {
        context.rippleGardenDataStore.edit { prefs ->
            prefs[Keys.FREE_POND_THEME] = theme.name
        }
    }

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        context.rippleGardenDataStore.edit { prefs ->
            val current = UserSettings(
                gameWorld = parseGameWorld(prefs[Keys.GAME_WORLD]),
                audioMode = parseEnum(prefs[Keys.AUDIO_MODE], AudioMode.MUSIC_AND_EFFECTS),
                musicVolume = (prefs[Keys.MUSIC_VOL] ?: 0.68f).coerceIn(0f, 1f),
                sfxVolume = (prefs[Keys.SFX_VOL] ?: 0.78f).coerceIn(0f, 1f),
                ambientVolume = (prefs[Keys.AMBIENT_VOL] ?: 0.58f).coerceIn(0f, 1f),
                hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                highContrast = prefs[Keys.HIGH_CONTRAST] ?: false,
                batterySaver30Fps = prefs[Keys.BATTERY_SAVER] ?: false,
                preferredTheme = parseEnum(prefs[Keys.PREFERRED_THEME], PondTheme.TWILIGHT),
                flowerStyle = parseEnum(prefs[Keys.FLOWER_STYLE], FlowerStyle.LOTUS),
                particleStyle = parseEnum(prefs[Keys.PARTICLE_STYLE], ParticleStyle.FIREFLIES),
                koiStyle = parseEnum(prefs[Keys.KOI_STYLE], KoiStyle.CLASSIC_POND),
                soundscapeStyle = parseEnum(prefs[Keys.SOUNDSCAPE_STYLE], SoundscapeStyle.TRANQUIL_POND),
                acousticEnsemble = parseEnum(prefs[Keys.ACOUSTIC_ENSEMBLE], AcousticEnsemble.FELT_PIANO)
            )
            val updated = transform(current)
            prefs[Keys.GAME_WORLD] = updated.gameWorld.name
            prefs[Keys.AUDIO_MODE] = updated.audioMode.name
            prefs[Keys.MUSIC_VOL] = updated.musicVolume.coerceIn(0f, 1f)
            prefs[Keys.SFX_VOL] = updated.sfxVolume.coerceIn(0f, 1f)
            prefs[Keys.AMBIENT_VOL] = updated.ambientVolume.coerceIn(0f, 1f)
            prefs[Keys.HAPTICS] = updated.hapticsEnabled
            prefs[Keys.REDUCED_MOTION] = updated.reducedMotion
            prefs[Keys.HIGH_CONTRAST] = updated.highContrast
            prefs[Keys.BATTERY_SAVER] = updated.batterySaver30Fps
            prefs[Keys.PREFERRED_THEME] = updated.preferredTheme.name
            prefs[Keys.FLOWER_STYLE] = updated.flowerStyle.name
            prefs[Keys.PARTICLE_STYLE] = updated.particleStyle.name
            prefs[Keys.KOI_STYLE] = updated.koiStyle.name
            prefs[Keys.SOUNDSCAPE_STYLE] = updated.soundscapeStyle.name
            prefs[Keys.ACOUSTIC_ENSEMBLE] = updated.acousticEnsemble.name
        }
    }

    /**
     * Persists a conflict-free merged progress snapshot from Cloud Firestore into local DataStore.
     */
    suspend fun applyMergedProgress(merged: GameProgress) {
        val safeDateKey = if (SecurityIntegrityHelper.isValidDateKey(merged.lastCompletedDailyKey)) {
            merged.lastCompletedDailyKey
        } else {
            ""
        }
        context.rippleGardenDataStore.edit { prefs ->
            prefs[Keys.COMPLETED_LEVELS] = encodeCompletedLevels(merged.completedLevels)
            prefs[Keys.CURRENT_LEVEL] = merged.currentLevel.coerceIn(1, MAX_LEVEL_ID)
            prefs[Keys.HIGHEST_ENDLESS] = merged.highestEndlessStage.coerceAtLeast(0)
            prefs[Keys.ONBOARDING_DONE] = merged.onboardingCompleted
            prefs[Keys.FREE_POND_THEME] = merged.freePondTheme.name
            prefs[Keys.LAST_DAILY_KEY] = safeDateKey
            prefs[Keys.TOTAL_DAILY_BLOOMS] = merged.totalDailyBlooms.coerceAtLeast(0)
            prefs[Keys.DAILY_STREAK] = merged.dailyStreak.coerceAtLeast(0)
            prefs[Keys.HARMONIC_BLOOMS] = merged.harmonicBloomsCount.coerceAtLeast(0)
        }
    }

    /**
     * Applies a synced settings snapshot from Cloud Firestore into local DataStore.
     */
    suspend fun applySyncedSettings(updated: UserSettings) {
        context.rippleGardenDataStore.edit { prefs ->
            prefs[Keys.GAME_WORLD] = updated.gameWorld.name
            prefs[Keys.AUDIO_MODE] = updated.audioMode.name
            prefs[Keys.MUSIC_VOL] = updated.musicVolume.coerceIn(0f, 1f)
            prefs[Keys.SFX_VOL] = updated.sfxVolume.coerceIn(0f, 1f)
            prefs[Keys.AMBIENT_VOL] = updated.ambientVolume.coerceIn(0f, 1f)
            prefs[Keys.HAPTICS] = updated.hapticsEnabled
            prefs[Keys.REDUCED_MOTION] = updated.reducedMotion
            prefs[Keys.HIGH_CONTRAST] = updated.highContrast
            prefs[Keys.BATTERY_SAVER] = updated.batterySaver30Fps
            prefs[Keys.PREFERRED_THEME] = updated.preferredTheme.name
            prefs[Keys.FLOWER_STYLE] = updated.flowerStyle.name
            prefs[Keys.PARTICLE_STYLE] = updated.particleStyle.name
            prefs[Keys.KOI_STYLE] = updated.koiStyle.name
            prefs[Keys.SOUNDSCAPE_STYLE] = updated.soundscapeStyle.name
            prefs[Keys.ACOUSTIC_ENSEMBLE] = updated.acousticEnsemble.name
        }
    }

    /**
     * Resets puzzle progress only — purchased Google Play entitlements and settings are always preserved.
     */
    suspend fun resetProgressOnly() {
        context.rippleGardenDataStore.edit { prefs ->
            prefs.remove(Keys.COMPLETED_LEVELS)
            prefs[Keys.CURRENT_LEVEL] = 1
            prefs[Keys.HIGHEST_ENDLESS] = 0
            prefs[Keys.ONBOARDING_DONE] = false
            prefs[Keys.HARMONIC_BLOOMS] = 0
        }
    }

    companion object {
        const val MAX_LEVEL_ID = 60
        private const val MAX_DECODE_LENGTH = 2048

        fun encodeCompletedLevels(map: Map<Int, Int>): String {
            return map.entries
                .filter { it.key in 1..MAX_LEVEL_ID }
                .sortedBy { it.key }
                .joinToString(",") { "${it.key}:${it.value.coerceIn(1, 3)}" }
        }

        fun decodeCompletedLevels(raw: String?): Map<Int, Int> {
            if (raw.isNullOrBlank()) return emptyMap()
            val bounded = raw.take(MAX_DECODE_LENGTH)
            val result = mutableMapOf<Int, Int>()
            bounded.split(",").forEach { token ->
                val parts = token.split(":")
                if (parts.size == 2) {
                    val lvl = parts[0].trim().toIntOrNull()
                    val petals = parts[1].trim().toIntOrNull()
                    if (lvl != null && petals != null && lvl in 1..MAX_LEVEL_ID) {
                        result[lvl] = petals.coerceIn(1, 3)
                    }
                }
            }
            return result
        }

        private fun parseGameWorld(raw: String?): GameWorld {
            if (!GameWorld.ENABLE_EXTRA_WORLDS) return GameWorld.CLASSIC_GARDEN
            return when (raw) {
                "RETRO_DAVE" -> GameWorld.RETRO_CAVERN
                "SHADOW_KNIGHT" -> GameWorld.NIGHT_OWL
                else -> parseEnum(raw, GameWorld.DEFAULT)
            }
        }

        private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
            if (raw.isNullOrBlank() || raw.length > 64) return fallback
            return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
        }
    }
}
