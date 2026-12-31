package com.materialapps.gallery.data

import com.materialapps.gallery.AppLocale
import com.materialapps.gallery.DEFAULT_SEED_ARGB
import com.materialapps.gallery.PRESETS_ARGB
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GallerySettingsTest {

    private class InMemoryPrefs : PrefsStore {
        val strings = mutableMapOf<String, String>()
        val ints = mutableMapOf<String, Int>()
        val booleans = mutableMapOf<String, Boolean>()

        override fun getString(key: String): String? = strings[key]
        override fun getInt(key: String, default: Int): Int = ints[key] ?: default
        override fun getBoolean(key: String, default: Boolean): Boolean = booleans[key] ?: default
        override fun putString(key: String, value: String) {
            strings[key] = value
        }

        override fun putInt(key: String, value: Int) {
            ints[key] = value
        }

        override fun putBoolean(key: String, value: Boolean) {
            booleans[key] = value
        }
    }

    @Test
    fun defaultsMatchContract() {
        val defaults = AppSettings()
        assertEquals(DEFAULT_SEED_ARGB, defaults.themeSeedArgb)
        assertEquals(0xFFFFC107.toInt(), defaults.themeSeedArgb)
        assertEquals(true, defaults.dynamicColor)
        assertEquals(DarkMode.SYSTEM, defaults.darkMode)
        assertEquals(AppLocale.SYSTEM_TAG, defaults.appLocale)
        assertEquals("", defaults.appLocale)
        assertEquals(GridSize.MEDIUM, defaults.gridSize)
    }

    @Test
    fun readFromEmptyStoreReturnsDefaults() {
        val prefs = InMemoryPrefs()
        assertEquals(AppSettings(), SettingsMapper.read(prefs))
        assertNull(prefs.strings[SettingsKeys.FAVORITES])
    }

    @Test
    fun keyConstantsMatchNames() {
        assertEquals("theme_seed", SettingsKeys.THEME_SEED)
        assertEquals("dynamic_color", SettingsKeys.DYNAMIC_COLOR)
        assertEquals("dark_mode", SettingsKeys.DARK_MODE)
        assertEquals("theme_preset", SettingsKeys.THEME_PRESET)
        assertEquals("app_locale", SettingsKeys.APP_LOCALE)
        assertEquals("grid_size", SettingsKeys.GRID_SIZE)
        assertEquals("favorites", SettingsKeys.FAVORITES)
    }

    @Test
    fun writeThenReadRoundTripNonDefaults() {
        val prefs = InMemoryPrefs()
        val settings = AppSettings(
            themeSeedArgb = PRESETS_ARGB[7],
            dynamicColor = false,
            darkMode = DarkMode.DARK,
            appLocale = "de",
        )
        SettingsMapper.write(prefs, settings)
        assertEquals(settings, SettingsMapper.read(prefs))
    }

    @Test
    fun writeUsesExactKeyNamesAndTypedValues() {
        val prefs = InMemoryPrefs()
        val settings = AppSettings(
            themeSeedArgb = PRESETS_ARGB[3],
            dynamicColor = false,
            darkMode = DarkMode.LIGHT,
            appLocale = "ja",
        )
        SettingsMapper.write(prefs, settings)

        val allKeys = prefs.strings.keys + prefs.ints.keys + prefs.booleans.keys
        assertEquals(
            setOf("theme_seed", "dynamic_color", "dark_mode", "theme_preset", "app_locale", "grid_size"),
            allKeys,
        )
        assertEquals(6, allKeys.size)

        assertEquals(PRESETS_ARGB[3], prefs.ints["theme_seed"])
        assertEquals(false, prefs.booleans["dynamic_color"])
        assertEquals("light", prefs.strings["dark_mode"])
        assertEquals(3, prefs.ints["theme_preset"])
        assertEquals("ja", prefs.strings["app_locale"])
        assertEquals("medium", prefs.strings["grid_size"])
    }

    @Test
    fun themePresetIndexIsWrittenForPresetsAndMinusOneOtherwise() {
        val prefs = InMemoryPrefs()
        SettingsMapper.write(prefs, AppSettings())
        assertEquals(1, prefs.ints["theme_preset"])

        SettingsMapper.write(prefs, AppSettings(themeSeedArgb = PRESETS_ARGB.last()))
        assertEquals(21, prefs.ints["theme_preset"])

        SettingsMapper.write(prefs, AppSettings(themeSeedArgb = 0xFF123456.toInt()))
        assertEquals(-1, prefs.ints["theme_preset"])
    }

    @Test
    fun enumStorageStringsMatchEncoding() {
        val prefs = InMemoryPrefs()
        SettingsMapper.write(prefs, AppSettings())
        assertEquals("system", prefs.strings["dark_mode"])
        SettingsMapper.write(prefs, AppSettings(darkMode = DarkMode.DARK))
        assertEquals("dark", prefs.strings["dark_mode"])
        SettingsMapper.write(prefs, AppSettings(darkMode = DarkMode.LIGHT))
        assertEquals("light", prefs.strings["dark_mode"])
    }

    @Test
    fun allDarkModesRoundTrip() {
        for (mode in DarkMode.entries) {
            val prefs = InMemoryPrefs()
            val settings = AppSettings().copy(darkMode = mode)
            SettingsMapper.write(prefs, settings)
            assertEquals(settings, SettingsMapper.read(prefs))
        }
    }

    @Test
    fun readStoredDarkModeStringsDirectly() {
        val prefs = InMemoryPrefs()
        prefs.strings["dark_mode"] = "light"
        assertEquals(DarkMode.LIGHT, SettingsMapper.read(prefs).darkMode)
        prefs.strings["dark_mode"] = "dark"
        assertEquals(DarkMode.DARK, SettingsMapper.read(prefs).darkMode)
        prefs.strings["dark_mode"] = "system"
        assertEquals(DarkMode.SYSTEM, SettingsMapper.read(prefs).darkMode)
    }

    @Test
    fun corruptDarkModeFallsBackToDefault() {
        val prefs = InMemoryPrefs()
        prefs.strings["dark_mode"] = "neon"
        assertEquals(DarkMode.SYSTEM, SettingsMapper.read(prefs).darkMode)
        prefs.strings["dark_mode"] = "DARK"
        assertEquals(DarkMode.SYSTEM, SettingsMapper.read(prefs).darkMode)
        prefs.strings["dark_mode"] = ""
        assertEquals(DarkMode.SYSTEM, SettingsMapper.read(prefs).darkMode)
    }

    @Test
    fun storedLocaleIsNormalizedOnRead() {
        val prefs = InMemoryPrefs()
        prefs.strings["app_locale"] = "de-DE"
        assertEquals("de", SettingsMapper.read(prefs).appLocale)
        prefs.strings["app_locale"] = "system"
        assertEquals(AppLocale.SYSTEM_TAG, SettingsMapper.read(prefs).appLocale)
        prefs.strings["app_locale"] = "xx-YY"
        assertEquals("en", SettingsMapper.read(prefs).appLocale)
        prefs.strings["app_locale"] = "zh-Hant-TW"
        assertEquals("zh-TW", SettingsMapper.read(prefs).appLocale)
    }

    @Test
    fun storedTransparentSeedIsNormalizedToOpaqueOnRead() {
        val prefs = InMemoryPrefs()
        prefs.ints["theme_seed"] = 0x00123456
        assertEquals(0xFF123456.toInt(), SettingsMapper.read(prefs).themeSeedArgb)
    }

    @Test
    fun themePresetIsUsedWhenThemeSeedIsAbsent() {
        val prefs = InMemoryPrefs()
        prefs.ints["theme_preset"] = 3
        assertEquals(
            PRESETS_ARGB[3] or 0xFF000000.toInt(),
            SettingsMapper.read(prefs).themeSeedArgb,
        )
    }

    @Test
    fun explicitNonDefaultThemeSeedWinsOverThemePreset() {
        val prefs = InMemoryPrefs()
        prefs.ints["theme_seed"] = PRESETS_ARGB[7]
        prefs.ints["theme_preset"] = 3
        assertEquals(PRESETS_ARGB[7], SettingsMapper.read(prefs).themeSeedArgb)
    }

    @Test
    fun noPrefsReadsDefaultSeed() {
        val prefs = InMemoryPrefs()
        assertEquals(DEFAULT_SEED_ARGB, SettingsMapper.read(prefs).themeSeedArgb)
    }

    @Test
    fun outOfRangeThemePresetFallsBackToDefaultSeed() {
        val prefs = InMemoryPrefs()
        prefs.ints["theme_preset"] = -1
        assertEquals(DEFAULT_SEED_ARGB, SettingsMapper.read(prefs).themeSeedArgb)
        prefs.ints["theme_preset"] = 99
        assertEquals(DEFAULT_SEED_ARGB, SettingsMapper.read(prefs).themeSeedArgb)
    }

    @Test
    fun wrongTypedValuesFallBackToDefaults() {
        val prefs = InMemoryPrefs()
        // Values stored under the wrong type are invisible to the matching getter.
        prefs.strings["theme_seed"] = "not-an-int"
        prefs.strings["dynamic_color"] = "true"
        prefs.ints["legacy_key"] = 1
        prefs.ints["dark_mode"] = 1
        prefs.booleans["app_locale"] = true
        assertEquals(AppSettings(), SettingsMapper.read(prefs))
    }

    @Test
    fun writeDoesNotTouchFavorites() {
        val prefs = InMemoryPrefs()
        prefs.strings["favorites"] = "3,1,2"
        SettingsMapper.write(
            prefs,
            AppSettings(
                themeSeedArgb = PRESETS_ARGB[0],
                dynamicColor = false,
                darkMode = DarkMode.DARK,
                appLocale = "ar",
            ),
        )
        assertEquals("3,1,2", prefs.strings["favorites"])
        val allKeys = prefs.strings.keys + prefs.ints.keys + prefs.booleans.keys
        assertEquals(
            setOf("theme_seed", "dynamic_color", "dark_mode", "theme_preset", "app_locale", "grid_size", "favorites"),
            allKeys,
        )
    }

    @Test
    fun storedLocaleAliasesAndBlanksAreNormalizedOnRead() {
        val prefs = InMemoryPrefs()
        prefs.strings["app_locale"] = "in"
        assertEquals("id", SettingsMapper.read(prefs).appLocale)
        prefs.strings["app_locale"] = "in-ID"
        assertEquals("id", SettingsMapper.read(prefs).appLocale)
        prefs.strings["app_locale"] = "   "
        assertEquals(AppLocale.SYSTEM_TAG, SettingsMapper.read(prefs).appLocale)
        prefs.strings["app_locale"] = "zh"
        assertEquals("zh-CN", SettingsMapper.read(prefs).appLocale)
        prefs.strings["app_locale"] = "zh-Hant"
        assertEquals("zh-TW", SettingsMapper.read(prefs).appLocale)
    }

    @Test
    fun gridSizeDefaultsToMediumAndRoundTrips() {
        assertEquals(GridSize.MEDIUM, AppSettings().gridSize)
        for (size in GridSize.entries) {
            val prefs = InMemoryPrefs()
            val settings = AppSettings(gridSize = size)
            SettingsMapper.write(prefs, settings)
            assertEquals(settings, SettingsMapper.read(prefs))
            assertEquals(size.key, prefs.strings["grid_size"])
        }
    }

    @Test
    fun invalidStoredGridSizeFallsBackToMedium() {
        val prefs = InMemoryPrefs()
        prefs.strings["grid_size"] = "huge"
        assertEquals(GridSize.MEDIUM, SettingsMapper.read(prefs).gridSize)
        prefs.strings["grid_size"] = "MEDIUM"
        assertEquals(GridSize.MEDIUM, SettingsMapper.read(prefs).gridSize)
        prefs.strings["grid_size"] = ""
        assertEquals(GridSize.MEDIUM, SettingsMapper.read(prefs).gridSize)
    }

    @Test
    fun gridSizeStepsClampAtEndsAndFromKeyMaps() {
        assertEquals(GridSize.SMALL, GridSize.SMALL.smaller())
        assertEquals(GridSize.SMALL, GridSize.MEDIUM.smaller())
        assertEquals(GridSize.MEDIUM, GridSize.LARGE.smaller())
        assertEquals(GridSize.MEDIUM, GridSize.SMALL.larger())
        assertEquals(GridSize.LARGE, GridSize.MEDIUM.larger())
        assertEquals(GridSize.LARGE, GridSize.LARGE.larger())

        assertEquals(GridSize.SMALL, GridSize.fromKey("small"))
        assertEquals(GridSize.MEDIUM, GridSize.fromKey("medium"))
        assertEquals(GridSize.LARGE, GridSize.fromKey("large"))
        assertEquals(GridSize.MEDIUM, GridSize.fromKey(null))
        assertEquals(GridSize.MEDIUM, GridSize.fromKey("unknown"))
    }
}
