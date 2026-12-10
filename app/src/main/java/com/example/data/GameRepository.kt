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
import com.example.model.AudioMode
import com.example.model.Entitlements
import com.example.model.FlowerStyle
import com.example.model.GameProgress
import com.example.model.KoiStyle
import com.example.model.ParticleStyle
import com.example.model.PondTheme
import com.example.model.SoundscapeStyle
import com.example.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.rippleGardenDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ripple_garden_local_store"
)

/**
 * Offline-first local persistence backed by Jetpack DataStore Preferences.
 * Persists puzzle progress, settings, seasonal customizations, and verified Google Play entitlements.
 */
class GameRepository(private val context: Context) {

    private object Keys {
        val COMPLETED_LEVELS = stringPreferencesKey("completed_levels_v1")
        val CURRENT_LEVEL = intPreferencesKey("current_level_v1")
        val HIGHEST_ENDLESS = intPreferencesKey("highest_endless_stage_v1")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done_v1")
        val FREE_POND_THEME = stringPreferencesKey("free_pond_theme_v1")
        val LAST_DAILY_KEY = stringPreferencesKey("last_daily_pond_key_v1")
        val TOTAL_DAILY_BLOOMS = intPreferencesKey("total_daily_blooms_v1")

        val OWNED_PRODUCTS = stringSetPreferencesKey("owned_store_products_v1")
        val DEBUG_PREVIEW_PRODUCTS = stringSetPreferencesKey("debug_preview_products_v1")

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
    }

    private val safeData: Flow<Preferences> = context.rippleGardenDataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }

    val progressFlow: Flow<GameProgress> = safeData.map { prefs ->
        GameProgress(
            completedLevels = decodeCompletedLevels(prefs[Keys.COMPLETED_LEVELS]),
            currentLevel = (prefs[Keys.CURRENT_LEVEL] ?: 1).coerceIn(1, 45),
            highestEndlessStage = (prefs[Keys.HIGHEST_ENDLESS] ?: 0).coerceAtLeast(0),
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            freePondTheme = parseEnum(prefs[Keys.FREE_POND_THEME], PondTheme.MORNING),
            lastCompletedDailyKey = prefs[Keys.LAST_DAILY_KEY] ?: "",
            totalDailyBlooms = (prefs[Keys.TOTAL_DAILY_BLOOMS] ?: 0).coerceAtLeast(0)
        )
    }

    val entitlementsFlow: Flow<Entitlements> = safeData.map { prefs ->
        val verified = prefs[Keys.OWNED_PRODUCTS] ?: emptySet()
        val debugPreview = if (BuildConfig.DEBUG) prefs[Keys.DEBUG_PREVIEW_PRODUCTS] ?: emptySet() else emptySet()
        Entitlements(ownedProductIds = verified + debugPreview)
    }

    val debugPreviewProductsFlow: Flow<Set<String>> = safeData.map { prefs ->
        if (BuildConfig.DEBUG) prefs[Keys.DEBUG_PREVIEW_PRODUCTS] ?: emptySet() else emptySet()
    }

    val settingsFlow: Flow<UserSettings> = safeData.map { prefs ->
        UserSettings(
            audioMode = parseEnum(prefs[Keys.AUDIO_MODE], AudioMode.MUSIC_AND_EFFECTS),
            musicVolume = (prefs[Keys.MUSIC_VOL] ?: 0.55f).coerceIn(0f, 1f),
            sfxVolume = (prefs[Keys.SFX_VOL] ?: 0.78f).coerceIn(0f, 1f),
            ambientVolume = (prefs[Keys.AMBIENT_VOL] ?: 0.65f).coerceIn(0f, 1f),
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            highContrast = prefs[Keys.HIGH_CONTRAST] ?: false,
            batterySaver30Fps = prefs[Keys.BATTERY_SAVER] ?: false,
            preferredTheme = parseEnum(prefs[Keys.PREFERRED_THEME], PondTheme.TWILIGHT),
            flowerStyle = parseEnum(prefs[Keys.FLOWER_STYLE], FlowerStyle.LOTUS),
            particleStyle = parseEnum(prefs[Keys.PARTICLE_STYLE], ParticleStyle.FIREFLIES),
            koiStyle = parseEnum(prefs[Keys.KOI_STYLE], KoiStyle.CLASSIC_POND),
            soundscapeStyle = parseEnum(prefs[Keys.SOUNDSCAPE_STYLE], SoundscapeStyle.TRANQUIL_POND)
        )
    }

    suspend fun recordVerifiedPurchases(productIds: Set<String>) {
        if (productIds.isEmpty()) return
        context.rippleGardenDataStore.edit { prefs ->
            val merged = (prefs[Keys.OWNED_PRODUCTS] ?: emptySet()) + productIds
            prefs[Keys.OWNED_PRODUCTS] = merged
        }
    }

    suspend fun setDebugPreviewProduct(productId: String, enabled: Boolean) {
        if (!BuildConfig.DEBUG) return
        context.rippleGardenDataStore.edit { prefs ->
            val current = prefs[Keys.DEBUG_PREVIEW_PRODUCTS] ?: emptySet()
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
        val safePetals = petalsEarned.coerceIn(1, 3)
        context.rippleGardenDataStore.edit { prefs ->
            val currentMap = decodeCompletedLevels(prefs[Keys.COMPLETED_LEVELS]).toMutableMap()
            val prev = currentMap[levelId] ?: 0
            if (safePetals > prev) {
                currentMap[levelId] = safePetals
            }
            prefs[Keys.COMPLETED_LEVELS] = encodeCompletedLevels(currentMap)
            val nextLevel = (levelId + 1).coerceAtMost(45)
            val savedCurrent = prefs[Keys.CURRENT_LEVEL] ?: 1
            if (nextLevel > savedCurrent) {
                prefs[Keys.CURRENT_LEVEL] = nextLevel
            }
        }
    }

    suspend fun setCurrentLevel(levelId: Int) {
        context.rippleGardenDataStore.edit { prefs ->
            prefs[Keys.CURRENT_LEVEL] = levelId.coerceIn(1, 45)
        }
    }

    suspend fun recordEndlessStageCompleted(stageNumber: Int) {
        context.rippleGardenDataStore.edit { prefs ->
            val prev = prefs[Keys.HIGHEST_ENDLESS] ?: 0
            if (stageNumber > prev) {
                prefs[Keys.HIGHEST_ENDLESS] = stageNumber
            }
        }
    }

    suspend fun recordDailyPondCompleted(dateKey: String) {
        context.rippleGardenDataStore.edit { prefs ->
            val prevKey = prefs[Keys.LAST_DAILY_KEY] ?: ""
            if (prevKey != dateKey) {
                prefs[Keys.LAST_DAILY_KEY] = dateKey
                prefs[Keys.TOTAL_DAILY_BLOOMS] = (prefs[Keys.TOTAL_DAILY_BLOOMS] ?: 0) + 1
            }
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
                audioMode = parseEnum(prefs[Keys.AUDIO_MODE], AudioMode.MUSIC_AND_EFFECTS),
                musicVolume = (prefs[Keys.MUSIC_VOL] ?: 0.55f).coerceIn(0f, 1f),
                sfxVolume = (prefs[Keys.SFX_VOL] ?: 0.78f).coerceIn(0f, 1f),
                ambientVolume = (prefs[Keys.AMBIENT_VOL] ?: 0.65f).coerceIn(0f, 1f),
                hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                highContrast = prefs[Keys.HIGH_CONTRAST] ?: false,
                batterySaver30Fps = prefs[Keys.BATTERY_SAVER] ?: false,
                preferredTheme = parseEnum(prefs[Keys.PREFERRED_THEME], PondTheme.TWILIGHT),
                flowerStyle = parseEnum(prefs[Keys.FLOWER_STYLE], FlowerStyle.LOTUS),
                particleStyle = parseEnum(prefs[Keys.PARTICLE_STYLE], ParticleStyle.FIREFLIES),
                koiStyle = parseEnum(prefs[Keys.KOI_STYLE], KoiStyle.CLASSIC_POND),
                soundscapeStyle = parseEnum(prefs[Keys.SOUNDSCAPE_STYLE], SoundscapeStyle.TRANQUIL_POND)
            )
            val updated = transform(current)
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
        }
    }

    companion object {
        fun encodeCompletedLevels(map: Map<Int, Int>): String {
            return map.entries
                .sortedBy { it.key }
                .joinToString(",") { "${it.key}:${it.value.coerceIn(1, 3)}" }
        }

        fun decodeCompletedLevels(raw: String?): Map<Int, Int> {
            if (raw.isNullOrBlank()) return emptyMap()
            val result = mutableMapOf<Int, Int>()
            raw.split(",").forEach { token ->
                val parts = token.split(":")
                if (parts.size == 2) {
                    val lvl = parts[0].trim().toIntOrNull()
                    val petals = parts[1].trim().toIntOrNull()
                    if (lvl != null && petals != null && lvl in 1..45) {
                        result[lvl] = petals.coerceIn(1, 3)
                    }
                }
            }
            return result
        }

        private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
            if (raw.isNullOrBlank()) return fallback
            return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
        }
    }
}
