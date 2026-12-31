package com.materialapps.gallery.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/** Shared maximum content width for single-column screens on larger windows (STYLE.md §7). */
val ExpandedContentMaxWidth = 840.dp

/** Font scale at or above which key labels step down and settings values stack. */
internal const val LargeFontScaleThreshold = 1.5f

/**
 * Window width size classes from STYLE.md §7 (pure, JVM-testable).
 *
 * Compact < 600dp, Medium 600–839dp, Expanded 840–1199dp, Large 1200–1599dp,
 * Extra-large ≥ 1600dp.
 */
enum class WindowSize {
    COMPACT,
    MEDIUM,
    EXPANDED,
    LARGE,
    EXTRA_LARGE;

    /** True from Expanded upward: single-column shells may cap content width here. */
    val isExpanded: Boolean get() = ordinal >= EXPANDED.ordinal

    companion object {
        const val MEDIUM_MIN_WIDTH_DP = 600
        const val EXPANDED_MIN_WIDTH_DP = 840
        const val LARGE_MIN_WIDTH_DP = 1200
        const val EXTRA_LARGE_MIN_WIDTH_DP = 1600

        fun fromWidthDp(widthDp: Int): WindowSize = when {
            widthDp < MEDIUM_MIN_WIDTH_DP -> COMPACT
            widthDp < EXPANDED_MIN_WIDTH_DP -> MEDIUM
            widthDp < LARGE_MIN_WIDTH_DP -> EXPANDED
            widthDp < EXTRA_LARGE_MIN_WIDTH_DP -> LARGE
            else -> EXTRA_LARGE
        }
    }
}

/** Reads the current window size class from the configuration (same source as sibling apps). */
@Composable
fun rememberWindowSize(): WindowSize {
    val configuration = LocalConfiguration.current
    return remember(configuration.screenWidthDp) {
        WindowSize.fromWidthDp(configuration.screenWidthDp)
    }
}

/** Primary navigation shell for the current window size. */
enum class NavMode { BAR, RAIL }

/** Compact windows use a bottom bar; Medium and wider use a navigation rail. */
fun navModeFor(size: WindowSize): NavMode =
    if (size == WindowSize.COMPACT) NavMode.BAR else NavMode.RAIL

/** Expanded and wider windows show Albums as a two-pane list-detail layout. */
fun isAlbumsTwoPane(size: WindowSize): Boolean = size.isExpanded
