package io.github.khaerldev.lyricradar.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    DYNAMIC("Dynamic album"),
    DEFAULT("App default"),
    CUSTOM("Custom"),
}

/** What is printed under the main lyric line. */
enum class SecondaryMode(val label: String) {
    OFF("Off"),
    ORIGINAL("Original"),
    TRANSLATE("Translate"),
}

data class AppSettings(
    val autoDetect: Boolean = true,
    val romanize: Boolean = true,
    val secondaryMode: SecondaryMode = SecondaryMode.TRANSLATE,
    val translationTarget: String = "system",
    val keepScreenOn: Boolean = true,
    val captureSeconds: Int = 9,
    val autoIntervalSeconds: Int = 60,
    val themeMode: ThemeMode = ThemeMode.DYNAMIC,
    val customAccent: Int = DEFAULT_ACCENT_ARGB,
    val cachedAlbumAccent: Int? = null,
    val cachedAlbumKey: String? = null,
) {
    companion object {
        /** Warm amber, mirrored from the theme default. */
        const val DEFAULT_ACCENT_ARGB: Int = 0xFFE0A046.toInt()
    }
}

class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("lyricradar.settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val value: AppSettings get() = _settings.value

    private fun load(): AppSettings = AppSettings(
        autoDetect = prefs.getBoolean(KEY_AUTO, true),
        romanize = prefs.getBoolean(KEY_ROMANIZE, true),
        secondaryMode = runCatching {
            SecondaryMode.valueOf(prefs.getString(KEY_SECONDARY, SecondaryMode.TRANSLATE.name)!!)
        }.getOrDefault(SecondaryMode.TRANSLATE),
        translationTarget = prefs.getString(KEY_TRANSLATION_TARGET, "system") ?: "system",
        keepScreenOn = prefs.getBoolean(KEY_AWAKE, true),
        captureSeconds = prefs.getInt(KEY_SECONDS, 9).coerceIn(5, 12),
        autoIntervalSeconds = prefs.getInt(KEY_INTERVAL, 60).coerceIn(20, 180),
        themeMode = runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.DYNAMIC.name)!!)
        }.getOrDefault(ThemeMode.DYNAMIC),
        customAccent = prefs.getInt(KEY_CUSTOM_ACCENT, AppSettings.DEFAULT_ACCENT_ARGB),
        cachedAlbumAccent = prefs.getInt(KEY_CACHED_ACCENT, 0).takeIf { it != 0 },
        cachedAlbumKey = prefs.getString(KEY_CACHED_ALBUM, null),
    )

    fun update(transform: (AppSettings) -> AppSettings): AppSettings {
        val next = transform(_settings.value)
        prefs.edit()
            .putBoolean(KEY_AUTO, next.autoDetect)
            .putBoolean(KEY_ROMANIZE, next.romanize)
            .putString(KEY_SECONDARY, next.secondaryMode.name)
            .putString(KEY_TRANSLATION_TARGET, next.translationTarget)
            .putBoolean(KEY_AWAKE, next.keepScreenOn)
            .putInt(KEY_SECONDS, next.captureSeconds)
            .putInt(KEY_INTERVAL, next.autoIntervalSeconds)
            .putString(KEY_THEME_MODE, next.themeMode.name)
            .putInt(KEY_CUSTOM_ACCENT, next.customAccent)
            .putInt(KEY_CACHED_ACCENT, next.cachedAlbumAccent ?: 0)
            .putString(KEY_CACHED_ALBUM, next.cachedAlbumKey)
            .apply()
        _settings.value = next
        return next
    }

    private companion object {
        const val KEY_AUTO = "auto"
        const val KEY_ROMANIZE = "romanize"
        const val KEY_SECONDARY = "secondary_mode"
        const val KEY_TRANSLATION_TARGET = "translation_target"
        const val KEY_AWAKE = "awake"
        const val KEY_SECONDS = "seconds"
        const val KEY_INTERVAL = "interval"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_CUSTOM_ACCENT = "custom_accent"
        const val KEY_CACHED_ACCENT = "cached_album_accent"
        const val KEY_CACHED_ALBUM = "cached_album_key"
    }
}
