package com.materialapps.gallery.data

import androidx.compose.runtime.Immutable
import com.materialapps.gallery.AppLocale
import com.materialapps.gallery.DEFAULT_SEED_ARGB
import com.materialapps.gallery.PRESETS_ARGB
import com.materialapps.gallery.presetIndexOf

enum class DarkMode { SYSTEM, LIGHT, DARK }

/** Photo grid tile size: adaptive minimum cell width in dp and its persisted key. */
enum class GridSize(val key: String, val minCellDp: Int) {
    SMALL("small", 80),
    MEDIUM("medium", 108),
    LARGE("large", 140),
    ;

    fun smaller(): GridSize = entries[(ordinal - 1).coerceAtLeast(0)]

    fun larger(): GridSize = entries[(ordinal + 1).coerceAtMost(entries.lastIndex)]

    companion object {
        fun fromKey(key: String?): GridSize = entries.firstOrNull { it.key == key } ?: MEDIUM
    }
}

/** Persistence keys. */
object SettingsKeys {
    const val THEME_SEED = "theme_seed"
    const val DYNAMIC_COLOR = "dynamic_color"
    const val DARK_MODE = "dark_mode"
    const val THEME_PRESET = "theme_preset"
    const val APP_LOCALE = "app_locale"
    const val GRID_SIZE = "grid_size"
    const val FAVORITES = "favorites"
}

/** User settings snapshot. [Immutable] for Compose: pure value data. */
@Immutable
data class AppSettings(
    val themeSeedArgb: Int = DEFAULT_SEED_ARGB,
    val dynamicColor: Boolean = true,
    val darkMode: DarkMode = DarkMode.SYSTEM,
    val appLocale: String = AppLocale.SYSTEM_TAG,
    val gridSize: GridSize = GridSize.MEDIUM,
)

/** Typed key/value persistence abstraction (backed by SharedPreferences on Android). */
interface PrefsStore {
    fun getString(key: String): String?
    fun getInt(key: String, default: Int): Int
    fun getBoolean(key: String, default: Boolean): Boolean
    fun putString(key: String, value: String)
    fun putInt(key: String, value: Int)
    fun putBoolean(key: String, value: Boolean)
}

/**
 * Maps [AppSettings] to and from [PrefsStore] using the stored key names and enum storage
 * strings. Favorites are managed separately by favorites storage and are never read or
 * written here.
 */
object SettingsMapper {

    fun read(store: PrefsStore): AppSettings {
        val defaults = AppSettings()
        val storedSeed = store.getInt(SettingsKeys.THEME_SEED, DEFAULT_SEED_ARGB)
        val seedSource = if (storedSeed == DEFAULT_SEED_ARGB) {
            store.getInt(SettingsKeys.THEME_PRESET, -1)
                .takeIf { it in PRESETS_ARGB.indices }
                ?.let { PRESETS_ARGB[it] }
                ?: storedSeed
        } else {
            storedSeed
        }
        val seed = seedSource or 0xFF000000.toInt()
        return AppSettings(
            themeSeedArgb = seed,
            dynamicColor = store.getBoolean(SettingsKeys.DYNAMIC_COLOR, defaults.dynamicColor),
            darkMode = parseDarkMode(store.getString(SettingsKeys.DARK_MODE)) ?: defaults.darkMode,
            appLocale = AppLocale.normalizeStored(store.getString(SettingsKeys.APP_LOCALE)),
            gridSize = GridSize.fromKey(store.getString(SettingsKeys.GRID_SIZE)),
        )
    }

    fun write(store: PrefsStore, settings: AppSettings) {
        store.putInt(SettingsKeys.THEME_SEED, settings.themeSeedArgb)
        store.putBoolean(SettingsKeys.DYNAMIC_COLOR, settings.dynamicColor)
        store.putString(SettingsKeys.DARK_MODE, encodeDarkMode(settings.darkMode))
        store.putInt(SettingsKeys.THEME_PRESET, presetIndexOf(settings.themeSeedArgb))
        store.putString(SettingsKeys.APP_LOCALE, settings.appLocale)
        store.putString(SettingsKeys.GRID_SIZE, settings.gridSize.key)
    }

    private fun parseDarkMode(value: String?): DarkMode? = when (value) {
        "system" -> DarkMode.SYSTEM
        "light" -> DarkMode.LIGHT
        "dark" -> DarkMode.DARK
        else -> null
    }

    private fun encodeDarkMode(value: DarkMode): String = when (value) {
        DarkMode.SYSTEM -> "system"
        DarkMode.LIGHT -> "light"
        DarkMode.DARK -> "dark"
    }
}
