package com.gymtracker.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    DARK, LIGHT, SYSTEM
}

/** Настройка темы: тёмная / светлая / как в системе. Хранится в SharedPreferences. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.SYSTEM)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    /**
     * Файлы фото перенесены в папку DCIM; повторный перенос не выполняется.
     * Флаг не ставится, пока был файл, перенести который не удалось.
     */
    var photosMovedToDcim: Boolean
        get() = prefs.getBoolean(KEY_PHOTOS_MOVED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_PHOTOS_MOVED, value).apply()
        }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_PHOTOS_MOVED = "photos_moved_to_dcim"
    }
}
