package com.example.midad.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private val Context.midadDataStore by preferencesDataStore(name = "midad_settings")
@Serializable data class AppSettings(
    val language: String = "ar", val inputMode: String = "all", val hapticsEnabled: Boolean = true,
    val motionEffects: Boolean = true, val onboardingDone: Boolean = false,
    val selectedScript: String = "kufic", val theme: String = "system", val noiseFactor: Float = 1f,
    val dailyReminder: Boolean = false,
    val dailyGoal: Int = 5,
    val favoriteGlyphIds: Set<String> = emptySet(),
    val guideOpacity: Float = .24f,
    val lessonGridEnabled: Boolean = true,
    // Defaults intentionally refer to the decoded legacy field, not a new fixed constant.
    val fingerNoiseFactor: Float = noiseFactor,
    val stylusNoiseFactor: Float = noiseFactor,
)

internal object SettingsValidation {
    const val MAX_FAVORITES = 1000
    private val glyphIdPattern = Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,179}")
    fun validGlyphId(value: String): Boolean = glyphIdPattern.matches(value)
    fun validate(value: AppSettings) {
        require(value.language in setOf("ar", "en") && value.inputMode in setOf("all", "stylus"))
        require(value.selectedScript in setOf("kufic", "ruqah") && value.theme in setOf("system", "light", "dark"))
        require(value.dailyGoal in setOf(5, 10, 20))
        require(value.guideOpacity.isFinite() && value.guideOpacity in .1f .. .6f)
        require(value.favoriteGlyphIds.size <= MAX_FAVORITES && value.favoriteGlyphIds.all(::validGlyphId))
        listOf(value.noiseFactor, value.fingerNoiseFactor, value.stylusNoiseFactor).forEach {
            require(it.isFinite() && it in .8f..1.4f)
        }
    }
}

class SettingsStore(context: Context) {
    internal val applicationContext = context.applicationContext
    private val store = applicationContext.midadDataStore
    // Storage failures propagate to the ViewModel's retryable error state; never imply erased data.
    val settings: Flow<AppSettings> = store.data.map(::decode)

    /** Reads the latest state and commits one validated mutation atomically across callers. */
    suspend fun transform(change: (AppSettings) -> AppSettings) {
        store.edit { preferences ->
            val next = change(decode(preferences))
            SettingsValidation.validate(next)
            encode(preferences, next)
        }
    }
    /** Full replacement is intentional for restoring a validated backup. */
    suspend fun update(value: AppSettings) {
        SettingsValidation.validate(value)
        store.edit { encode(it, value) }
    }
    suspend fun reset() { store.edit { it.clear() } }

    private fun decode(p: Preferences): AppSettings {
        fun profile(key: Preferences.Key<Float>, fallback: Float) = p[key]?.takeIf { it.isFinite() }?.coerceIn(.8f, 1.4f) ?: fallback
        val legacyNoise = profile(NOISE, 1f)
        return AppSettings(
            language = p[LANGUAGE]?.takeIf { it in setOf("ar", "en") } ?: "ar",
            inputMode = p[INPUT]?.takeIf { it in setOf("all", "stylus") } ?: "all",
            hapticsEnabled = p[HAPTICS] ?: true, motionEffects = p[MOTION] ?: true,
            onboardingDone = p[ONBOARDING] ?: false,
            selectedScript = p[SCRIPT]?.takeIf { it in setOf("kufic", "ruqah") } ?: "kufic",
            theme = p[THEME]?.takeIf { it in setOf("system", "light", "dark") } ?: "system",
            noiseFactor = legacyNoise, dailyReminder = p[REMINDER] ?: false,
            dailyGoal = p[GOAL]?.takeIf { it in setOf(5, 10, 20) } ?: 5,
            favoriteGlyphIds = p[FAVORITES].orEmpty().filter(SettingsValidation::validGlyphId).sorted().take(SettingsValidation.MAX_FAVORITES).toSet(),
            guideOpacity = p[GUIDE_OPACITY]?.takeIf { it.isFinite() }?.coerceIn(.1f, .6f) ?: .24f,
            lessonGridEnabled = p[LESSON_GRID] ?: true,
            fingerNoiseFactor = profile(FINGER_NOISE, legacyNoise), stylusNoiseFactor = profile(STYLUS_NOISE, legacyNoise),
        )
    }
    private fun encode(p: MutablePreferences, value: AppSettings) {
        p[LANGUAGE] = value.language; p[INPUT] = value.inputMode; p[HAPTICS] = value.hapticsEnabled
        p[MOTION] = value.motionEffects; p[ONBOARDING] = value.onboardingDone; p[SCRIPT] = value.selectedScript
        p[THEME] = value.theme; p[NOISE] = value.noiseFactor; p[REMINDER] = value.dailyReminder
        p[GOAL] = value.dailyGoal; p[FAVORITES] = value.favoriteGlyphIds.toSet(); p[GUIDE_OPACITY] = value.guideOpacity
        p[LESSON_GRID] = value.lessonGridEnabled; p[FINGER_NOISE] = value.fingerNoiseFactor; p[STYLUS_NOISE] = value.stylusNoiseFactor
    }
    private companion object {
        val LANGUAGE = stringPreferencesKey("language"); val INPUT = stringPreferencesKey("input_mode")
        val HAPTICS = booleanPreferencesKey("haptics"); val MOTION = booleanPreferencesKey("motion")
        val ONBOARDING = booleanPreferencesKey("onboarding"); val SCRIPT = stringPreferencesKey("script")
        val THEME = stringPreferencesKey("theme"); val NOISE = floatPreferencesKey("noise")
        val REMINDER = booleanPreferencesKey("reminder"); val GOAL = intPreferencesKey("daily_goal")
        val FAVORITES = stringSetPreferencesKey("favorite_glyph_ids"); val GUIDE_OPACITY = floatPreferencesKey("guide_opacity")
        val LESSON_GRID = booleanPreferencesKey("lesson_grid_enabled"); val FINGER_NOISE = floatPreferencesKey("finger_noise_factor")
        val STYLUS_NOISE = floatPreferencesKey("stylus_noise_factor")
    }
}
