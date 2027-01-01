package com.northstar.pdfstudio.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.northstar.pdfstudio.core.model.AccentChoice
import com.northstar.pdfstudio.core.model.AppSettings
import com.northstar.pdfstudio.core.model.GestureAction
import com.northstar.pdfstudio.core.model.ReadingMode
import com.northstar.pdfstudio.core.model.ThemeMode
import com.northstar.pdfstudio.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.northstarSettingsStore: DataStore<Preferences> by preferencesDataStore(name = "northstar_settings")

class DataStoreSettingsRepository(context: Context) : SettingsRepository {

    private val dataStore = context.applicationContext.northstarSettingsStore

    override val settings: Flow<AppSettings> = dataStore.data.map { it.toAppSettings() }

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { prefs ->
            val next = sanitize(transform(prefs.toAppSettings()))
            prefs.write(next)
        }
    }

    override suspend fun reset() {
        dataStore.edit { it.clear() }
    }

    private fun Preferences.toAppSettings(): AppSettings {
        val d = AppSettings()
        return sanitize(
            AppSettings(
                themeMode = enumOr(this[THEME_MODE], d.themeMode),
                accent = enumOr(this[ACCENT], d.accent),
                reducedMotion = this[REDUCED_MOTION] ?: d.reducedMotion,
                palmRejection = this[PALM_REJECTION] ?: d.palmRejection,
                pressureSensitivity = this[PRESSURE_SENSITIVITY] ?: d.pressureSensitivity,
                strokeSmoothing = this[STROKE_SMOOTHING] ?: d.strokeSmoothing,
                oneFingerWrites = this[ONE_FINGER_WRITES] ?: d.oneFingerWrites,
                twoFingerTap = enumOr(this[TWO_FINGER_TAP], d.twoFingerTap),
                threeFingerTap = enumOr(this[THREE_FINGER_TAP], d.threeFingerTap),
                defaultView = enumOr(this[DEFAULT_VIEW], d.defaultView),
                pageSpacingDp = this[PAGE_SPACING_DP] ?: d.pageSpacingDp,
                fullScreenReading = this[FULL_SCREEN_READING] ?: d.fullScreenReading,
                autosaveDelayMs = this[AUTOSAVE_DELAY_MS] ?: d.autosaveDelayMs,
                exportAnonymousByDefault = this[EXPORT_ANONYMOUS] ?: d.exportAnonymousByDefault,
                exportFlattenByDefault = this[EXPORT_FLATTEN] ?: d.exportFlattenByDefault,
                timerDurationMinutes = this[TIMER_DURATION_MINUTES] ?: d.timerDurationMinutes,
            ),
        )
    }

    private fun MutablePreferences.write(s: AppSettings) {
        this[THEME_MODE] = s.themeMode.name
        this[ACCENT] = s.accent.name
        this[REDUCED_MOTION] = s.reducedMotion
        this[PALM_REJECTION] = s.palmRejection
        this[PRESSURE_SENSITIVITY] = s.pressureSensitivity
        this[STROKE_SMOOTHING] = s.strokeSmoothing
        this[ONE_FINGER_WRITES] = s.oneFingerWrites
        this[TWO_FINGER_TAP] = s.twoFingerTap.name
        this[THREE_FINGER_TAP] = s.threeFingerTap.name
        this[DEFAULT_VIEW] = s.defaultView.name
        this[PAGE_SPACING_DP] = s.pageSpacingDp
        this[FULL_SCREEN_READING] = s.fullScreenReading
        this[AUTOSAVE_DELAY_MS] = s.autosaveDelayMs
        this[EXPORT_ANONYMOUS] = s.exportAnonymousByDefault
        this[EXPORT_FLATTEN] = s.exportFlattenByDefault
        this[TIMER_DURATION_MINUTES] = s.timerDurationMinutes
    }

    private fun sanitize(s: AppSettings): AppSettings = s.copy(
        pressureSensitivity = s.pressureSensitivity.coerceIn(0f, 1f),
        strokeSmoothing = s.strokeSmoothing.coerceIn(0f, 0.9f),
        pageSpacingDp = s.pageSpacingDp.coerceIn(0, 32),
        autosaveDelayMs = s.autosaveDelayMs.coerceIn(50, 3000),
        timerDurationMinutes = s.timerDurationMinutes.coerceIn(1, 240),
    )

    private inline fun <reified T : Enum<T>> enumOr(raw: String?, default: T): T =
        raw?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val PALM_REJECTION = booleanPreferencesKey("palm_rejection")
        val PRESSURE_SENSITIVITY = floatPreferencesKey("pressure_sensitivity")
        val STROKE_SMOOTHING = floatPreferencesKey("stroke_smoothing")
        val ONE_FINGER_WRITES = booleanPreferencesKey("one_finger_writes")
        val TWO_FINGER_TAP = stringPreferencesKey("two_finger_tap")
        val THREE_FINGER_TAP = stringPreferencesKey("three_finger_tap")
        val DEFAULT_VIEW = stringPreferencesKey("default_view")
        val PAGE_SPACING_DP = intPreferencesKey("page_spacing_dp")
        val FULL_SCREEN_READING = booleanPreferencesKey("full_screen_reading")
        val AUTOSAVE_DELAY_MS = intPreferencesKey("autosave_delay_ms")
        val EXPORT_ANONYMOUS = booleanPreferencesKey("export_anonymous")
        val EXPORT_FLATTEN = booleanPreferencesKey("export_flatten")
        val TIMER_DURATION_MINUTES = intPreferencesKey("timer_duration_minutes")
    }
}
