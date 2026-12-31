package com.materialapps.gallery.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowSizeTest {

    @Test
    fun classifiesStyleBreakpoints() {
        assertEquals(WindowSize.COMPACT, WindowSize.fromWidthDp(0))
        assertEquals(WindowSize.COMPACT, WindowSize.fromWidthDp(320))
        assertEquals(WindowSize.COMPACT, WindowSize.fromWidthDp(599))
        assertEquals(WindowSize.MEDIUM, WindowSize.fromWidthDp(600))
        assertEquals(WindowSize.MEDIUM, WindowSize.fromWidthDp(839))
        assertEquals(WindowSize.EXPANDED, WindowSize.fromWidthDp(840))
        assertEquals(WindowSize.EXPANDED, WindowSize.fromWidthDp(1199))
        assertEquals(WindowSize.LARGE, WindowSize.fromWidthDp(1200))
        assertEquals(WindowSize.LARGE, WindowSize.fromWidthDp(1599))
        assertEquals(WindowSize.EXTRA_LARGE, WindowSize.fromWidthDp(1600))
        assertEquals(WindowSize.EXTRA_LARGE, WindowSize.fromWidthDp(2400))
    }

    @Test
    fun isExpandedStartsAtExpandedClass() {
        assertFalse(WindowSize.COMPACT.isExpanded)
        assertFalse(WindowSize.MEDIUM.isExpanded)
        assertTrue(WindowSize.EXPANDED.isExpanded)
        assertTrue(WindowSize.LARGE.isExpanded)
        assertTrue(WindowSize.EXTRA_LARGE.isExpanded)
    }

    @Test
    fun navModeIsBarOnlyOnCompactAndRailOtherwise() {
        assertEquals(NavMode.BAR, navModeFor(WindowSize.COMPACT))
        assertEquals(NavMode.RAIL, navModeFor(WindowSize.MEDIUM))
        assertEquals(NavMode.RAIL, navModeFor(WindowSize.EXPANDED))
        assertEquals(NavMode.RAIL, navModeFor(WindowSize.LARGE))
        assertEquals(NavMode.RAIL, navModeFor(WindowSize.EXTRA_LARGE))
        for (size in WindowSize.entries) {
            assertEquals(
                if (size == WindowSize.COMPACT) NavMode.BAR else NavMode.RAIL,
                navModeFor(size),
            )
        }
    }

    @Test
    fun albumsTwoPaneOnlyFromExpandedClass() {
        assertFalse(isAlbumsTwoPane(WindowSize.COMPACT))
        assertFalse(isAlbumsTwoPane(WindowSize.MEDIUM))
        assertTrue(isAlbumsTwoPane(WindowSize.EXPANDED))
        assertTrue(isAlbumsTwoPane(WindowSize.LARGE))
        assertTrue(isAlbumsTwoPane(WindowSize.EXTRA_LARGE))
    }

    @Test
    fun negativeWidthIsCompact() {
        assertEquals(WindowSize.COMPACT, WindowSize.fromWidthDp(-1))
        assertEquals(WindowSize.COMPACT, WindowSize.fromWidthDp(-600))
        assertEquals(WindowSize.COMPACT, WindowSize.fromWidthDp(Int.MIN_VALUE))
        assertEquals(NavMode.BAR, navModeFor(WindowSize.fromWidthDp(-1)))
    }
}
