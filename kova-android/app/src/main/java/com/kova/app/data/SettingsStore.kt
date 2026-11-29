package com.kova.app.data

import android.content.Context
import com.kova.app.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Small SharedPreferences-backed store for app-level settings: theme mode,
 * accent color, motion level and note-grid density. Everything stays
 * on-device.
 */
class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(readThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _accentId = MutableStateFlow(readAccentId())
    val accentId: StateFlow<String> = _accentId.asStateFlow()

    private val _motionFull = MutableStateFlow(readMotionFull())
    val motionFull: StateFlow<Boolean> = _motionFull.asStateFlow()

    private val _gridColumns = MutableStateFlow(readGridColumns())
    val gridColumns: StateFlow<Int> = _gridColumns.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setAccentId(id: String) {
        prefs.edit().putString(KEY_ACCENT, id).apply()
        _accentId.value = id
    }

    fun setMotionFull(full: Boolean) {
        prefs.edit().putBoolean(KEY_MOTION, full).apply()
        _motionFull.value = full
    }

    fun setGridColumns(columns: Int) {
        val clamped = columns.coerceIn(1, 3)
        prefs.edit().putInt(KEY_COLUMNS, clamped).apply()
        _gridColumns.value = clamped
    }

    private fun readThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, null) ?: return ThemeMode.SYSTEM
        return runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }

    private fun readAccentId(): String =
        prefs.getString(KEY_ACCENT, null) ?: "kova"

    private fun readMotionFull(): Boolean =
        prefs.getBoolean(KEY_MOTION, true)

    private fun readGridColumns(): Int =
        prefs.getInt(KEY_COLUMNS, 2)

    private companion object {
        const val PREFS_NAME = "kova_settings"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_ACCENT = "accent_id"
        const val KEY_MOTION = "motion_full"
        const val KEY_COLUMNS = "grid_columns"
    }
}
