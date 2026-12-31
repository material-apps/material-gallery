package com.materialapps.gallery.ui.screens

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.materialapps.gallery.AppLocale
import com.materialapps.gallery.R
import com.materialapps.gallery.data.AppSettings
import com.materialapps.gallery.data.DarkMode
import com.materialapps.gallery.data.GridSize
import com.materialapps.gallery.ui.ExpandedContentMaxWidth
import com.materialapps.gallery.ui.components.ChoiceSheet
import com.materialapps.gallery.ui.components.SeedSwatch
import com.materialapps.gallery.ui.components.SettingsCard
import com.materialapps.gallery.ui.components.SettingsCardPosition
import com.materialapps.gallery.ui.components.SettingsRow
import com.materialapps.gallery.ui.components.SettingsSection
import com.materialapps.gallery.ui.components.SettingsSwitchRow
import com.materialapps.gallery.ui.components.ThemePresetSheet
import com.materialapps.gallery.ui.components.presetLabelRes

/** Layout constants (no inline dp at call sites). */
private val ScreenPadding = 16.dp
private val ScreenVerticalPadding = 16.dp
private val SectionSpacing = 24.dp
private val ThemeColorSwatchSize = 24.dp

private const val DialogDarkMode = "dark_mode"
private const val DialogThemeColor = "theme_color"
private const val DialogGridSize = "grid_size"
private const val DialogLanguage = "language"

/**
 * Settings screen: Appearance (dark mode, dynamic color, theme color, grid size),
 * Language (system + 20 locales), and the About entry. All settings live in the
 * single [AppSettings] state owned by the root and are persisted through [onSettingsChange].
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }

    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dynamicActive = dynamicSupported && settings.dynamicColor

    // Wider windows keep the settings column at a readable measure, centered.
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = ExpandedContentMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = ScreenVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(SectionSpacing),
        ) {
            SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
                SettingsCard(position = SettingsCardPosition.Top) {
                    SettingsRow(
                        title = stringResource(R.string.setting_dark_mode),
                        value = stringResource(darkModeLabelRes(settings.darkMode)),
                        onClick = { dialog = DialogDarkMode },
                    )
                }
                SettingsCard(position = SettingsCardPosition.Middle) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.setting_dynamic_color),
                        supporting = stringResource(
                            if (!dynamicSupported) {
                                R.string.setting_dynamic_color_unavailable
                            } else {
                                R.string.setting_dynamic_color_desc
                            },
                        ),
                        checked = dynamicActive,
                        enabled = dynamicSupported,
                        onCheckedChange = { enabled ->
                            onSettingsChange(settings.copy(dynamicColor = enabled))
                        },
                    )
                }
                SettingsCard(position = SettingsCardPosition.Middle) {
                    SettingsRow(
                        title = stringResource(R.string.setting_theme_color),
                        supporting = stringResource(
                            if (dynamicActive) {
                                R.string.setting_theme_color_disabled
                            } else {
                                R.string.setting_theme_color_desc
                            },
                        ),
                        value = stringResource(presetLabelRes(settings.themeSeedArgb)),
                        enabled = !dynamicActive,
                        onClick = { dialog = DialogThemeColor },
                        trailing = {
                            SeedSwatch(
                                color = Color(settings.themeSeedArgb),
                                size = ThemeColorSwatchSize,
                            )
                        },
                    )
                }
                SettingsCard(position = SettingsCardPosition.Bottom) {
                    SettingsRow(
                        title = stringResource(R.string.setting_grid_size),
                        supporting = stringResource(R.string.setting_grid_size_desc),
                        value = stringResource(gridSizeLabelRes(settings.gridSize)),
                        onClick = { dialog = DialogGridSize },
                    )
                }
            }

            SettingsSection(title = stringResource(R.string.settings_section_language)) {
                SettingsCard {
                    SettingsRow(
                        title = stringResource(R.string.setting_language),
                        value = stringResource(
                            languageLabelRes(AppLocale.normalizeStored(settings.appLocale)),
                        ),
                        onClick = { dialog = DialogLanguage },
                    )
                }
            }

            SettingsSection(title = stringResource(R.string.settings_section_about)) {
                SettingsCard {
                    SettingsRow(
                        title = stringResource(R.string.setting_about),
                        onClick = onOpenAbout,
                    )
                }
            }
        }
    }

    when (dialog) {
        DialogDarkMode -> ChoiceSheet(
            title = stringResource(R.string.setting_dark_mode),
            options = listOf(
                stringResource(R.string.dark_system) to DarkMode.SYSTEM,
                stringResource(R.string.dark_light) to DarkMode.LIGHT,
                stringResource(R.string.dark_dark) to DarkMode.DARK,
            ),
            selected = settings.darkMode,
            onDismiss = { dialog = null },
            onSelect = { mode ->
                onSettingsChange(settings.copy(darkMode = mode))
                dialog = null
            },
        )

        DialogGridSize -> ChoiceSheet(
            title = stringResource(R.string.setting_grid_size),
            options = GridSize.entries.map { stringResource(gridSizeLabelRes(it)) to it },
            selected = settings.gridSize,
            onDismiss = { dialog = null },
            onSelect = { size ->
                onSettingsChange(settings.copy(gridSize = size))
                dialog = null
            },
        )

        DialogLanguage -> ChoiceSheet(
            title = stringResource(R.string.setting_language),
            options = LanguageOptions.map { stringResource(it.nameRes) to it.tag },
            selected = AppLocale.normalizeStored(settings.appLocale),
            onDismiss = { dialog = null },
            onSelect = { tag ->
                dialog = null
                val clean = AppLocale.normalizeStored(tag)
                AppLocale.select(context, clean)
                onSettingsChange(settings.copy(appLocale = clean))
                // Android 13+ recreates the activity itself when LocaleManager changes.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    activity?.recreate()
                }
            },
        )

        DialogThemeColor -> ThemePresetSheet(
            title = stringResource(R.string.setting_theme_color),
            subtitle = stringResource(R.string.setting_theme_color_desc),
            selectedSeed = settings.themeSeedArgb,
            onSelect = { _, seed ->
                onSettingsChange(
                    settings.copy(
                        themeSeedArgb = seed,
                        dynamicColor = false,
                    ),
                )
                dialog = null
            },
            onDismiss = { dialog = null },
        )
    }
}

@StringRes
private fun darkModeLabelRes(mode: DarkMode): Int = when (mode) {
    DarkMode.SYSTEM -> R.string.dark_system
    DarkMode.LIGHT -> R.string.dark_light
    DarkMode.DARK -> R.string.dark_dark
}

@StringRes
private fun gridSizeLabelRes(size: GridSize): Int = when (size) {
    GridSize.SMALL -> R.string.grid_size_small
    GridSize.MEDIUM -> R.string.grid_size_medium
    GridSize.LARGE -> R.string.grid_size_large
}

private data class LanguageOption(val tag: String, @StringRes val nameRes: Int)

/**
 * Picker order matches DESIGN.md Localization and [AppLocale.SUPPORTED_TAGS]:
 * system default first, then English, then the remaining languages alphabetically
 * by English language name. Language names stay in their own language.
 */
private val LanguageOptions = listOf(
    LanguageOption(AppLocale.SYSTEM_TAG, R.string.language_system),
    LanguageOption("en", R.string.language_option_en),
    LanguageOption("ar", R.string.language_option_ar),
    LanguageOption("bn", R.string.language_option_bn),
    LanguageOption("zh-CN", R.string.language_option_zh_cn),
    LanguageOption("zh-TW", R.string.language_option_zh_tw),
    LanguageOption("nl", R.string.language_option_nl),
    LanguageOption("fr", R.string.language_option_fr),
    LanguageOption("de", R.string.language_option_de),
    LanguageOption("hi", R.string.language_option_hi),
    LanguageOption("id", R.string.language_option_id),
    LanguageOption("it", R.string.language_option_it),
    LanguageOption("ja", R.string.language_option_ja),
    LanguageOption("ko", R.string.language_option_ko),
    LanguageOption("pl", R.string.language_option_pl),
    LanguageOption("pt", R.string.language_option_pt),
    LanguageOption("ru", R.string.language_option_ru),
    LanguageOption("es", R.string.language_option_es),
    LanguageOption("tr", R.string.language_option_tr),
    LanguageOption("ur", R.string.language_option_ur),
    LanguageOption("vi", R.string.language_option_vi),
)

@StringRes
private fun languageLabelRes(tag: String): Int =
    LanguageOptions.firstOrNull { it.tag == tag }?.nameRes ?: R.string.language_option_en
