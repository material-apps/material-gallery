package com.materialapps.gallery.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavStateTest {

    @Test
    fun initialStateDefaultsToPhotosWithNoDetails() {
        val state = NavState()
        assertEquals(TopLevel.PHOTOS, state.top)
        assertTrue(state.details.isEmpty())
        assertNull(state.currentDetail)
        assertFalse(state.canGoBack)
    }

    @Test
    fun selectTopAlwaysClearsDetails() {
        val state = NavState()
            .push(DetailRoute.About)
            .push(DetailRoute.Album("bucket"))

        val switched = state.selectTop(TopLevel.ALBUMS)
        assertEquals(TopLevel.ALBUMS, switched.top)
        assertTrue(switched.details.isEmpty())
        assertNull(switched.currentDetail)
        assertFalse(switched.canGoBack)
    }

    @Test
    fun pushAndBackManageDetailStack() {
        val album = DetailRoute.Album("b1")
        val viewer = DetailRoute.Viewer(ViewerSource.ALBUM, 2, "b1")
        val pushed = NavState(top = TopLevel.ALBUMS).push(album).push(viewer)

        assertEquals(listOf(album, viewer), pushed.details)
        assertEquals(viewer, pushed.currentDetail)
        assertTrue(pushed.canGoBack)

        val backOnce = pushed.back()
        assertEquals(listOf(album), backOnce?.details)
        assertEquals(album, backOnce?.currentDetail)
        assertEquals(TopLevel.ALBUMS, backOnce?.top)

        val backTwice = backOnce?.back()
        assertEquals(NavState(top = TopLevel.ALBUMS), backTwice)
        assertFalse(backTwice!!.canGoBack)
    }

    @Test
    fun backAtRootReturnsNull() {
        assertNull(NavState().back())
        assertNull(NavState(top = TopLevel.SETTINGS).back())
    }

    @Test
    fun toKeysAndFromKeysRoundTrip() {
        val original = NavState(
            top = TopLevel.ALBUMS,
            details = listOf(
                DetailRoute.About,
                DetailRoute.Album("bucket:with:colons"),
                DetailRoute.Viewer(ViewerSource.FAVORITES, 3, null),
                DetailRoute.Viewer(ViewerSource.ALBUM, 0, "bucket:with:colons"),
                DetailRoute.Viewer(ViewerSource.PHOTOS, 12),
                DetailRoute.Licenses,
            ),
        )
        val keys = original.toKeys()
        assertEquals(
            listOf(
                "albums",
                "about",
                "album:bucket:with:colons",
                "viewer:FAVORITES:3:",
                "viewer:ALBUM:0:bucket:with:colons",
                "viewer:PHOTOS:12:",
                "licenses",
            ),
            keys,
        )
        assertEquals(original, NavState.fromKeys(keys))
    }

    @Test
    fun topLevelFromKeyCoversAllLevels() {
        for (level in TopLevel.entries) {
            assertEquals(level, TopLevel.fromKey(level.key))
        }
        assertNull(TopLevel.fromKey("photos2"))
        assertNull(TopLevel.fromKey(""))
    }

    @Test
    fun detailKeysRoundTrip() {
        val routes = listOf(
            DetailRoute.About,
            DetailRoute.Licenses,
            DetailRoute.Album("a:b"),
            DetailRoute.Viewer(ViewerSource.PHOTOS, 0, null),
            DetailRoute.Viewer(ViewerSource.FAVORITES, 7, "album:1"),
            DetailRoute.Viewer(ViewerSource.ALBUM, 4, "b"),
        )
        for (route in routes) {
            assertEquals(route, DetailRoute.fromKey(route.key))
        }
        assertEquals("about", DetailRoute.About.key)
        assertEquals("licenses", DetailRoute.Licenses.key)
        assertEquals("album:a:b", DetailRoute.Album("a:b").key)
        assertEquals("viewer:PHOTOS:0:", DetailRoute.Viewer(ViewerSource.PHOTOS, 0, null).key)
        assertEquals(
            "viewer:FAVORITES:7:album:1",
            DetailRoute.Viewer(ViewerSource.FAVORITES, 7, "album:1").key,
        )
    }

    @Test
    fun viewerEmptyAlbumIdParsesAsNull() {
        assertEquals(
            DetailRoute.Viewer(ViewerSource.ALBUM, 5, null),
            DetailRoute.fromKey("viewer:ALBUM:5:"),
        )
        assertEquals(
            DetailRoute.Viewer(ViewerSource.PHOTOS, 0, "x:y"),
            DetailRoute.fromKey("viewer:PHOTOS:0:x:y"),
        )
    }

    @Test
    fun routeFromKeyRejectsInvalidKeys() {
        val invalid = listOf(
            "",
            "photos",
            "about:extra",
            "licenses:x",
            "album",
            "other:1",
            "viewer",
            "viewer:",
            "viewer:PHOTOS",
            "viewer:PHOTOS:1",
            "viewer:BOGUS:0:",
            "viewer:photos:0:",
            "viewer:PHOTOS:-1:",
            "viewer:PHOTOS:x:",
            "viewer:PHOTOS:1.5:",
        )
        for (key in invalid) {
            assertNull("Expected null for '$key'", DetailRoute.fromKey(key))
        }
    }

    @Test
    fun fromKeysRejectsNullOrEmptyLists() {
        assertNull(NavState.fromKeys(null))
        assertNull(NavState.fromKeys(emptyList()))
    }

    @Test
    fun fromKeysRejectsInvalidTopLevel() {
        assertNull(NavState.fromKeys(listOf("about")))
        assertNull(NavState.fromKeys(listOf("nope")))
        assertNull(NavState.fromKeys(listOf("about", "about")))
    }

    @Test
    fun fromKeysRejectsPartialInvalidLists() {
        assertNull(NavState.fromKeys(listOf("photos", "unknown")))
        assertNull(NavState.fromKeys(listOf("photos", "about", "bogus", "licenses")))
        assertNull(
            NavState.fromKeys(
                listOf("albums", "album:a", "viewer:ALBUM:-1:a", "about"),
            ),
        )
    }

    @Test
    fun fromKeysAcceptsTopLevelOnly() {
        val state = NavState.fromKeys(listOf("favorites"))
        assertEquals(NavState(top = TopLevel.FAVORITES), state)
        assertEquals(TopLevel.SETTINGS, NavState.fromKeys(listOf("settings"))?.top)
    }

    @Test
    fun viewerKeysRoundTripWithLargeIndicesAndColonAlbumIds() {
        for (source in ViewerSource.entries) {
            val route = DetailRoute.Viewer(source, Int.MAX_VALUE, "album:with:colons")
            assertEquals("viewer:${source.name}:2147483647:album:with:colons", route.key)
            assertEquals(route, DetailRoute.fromKey(route.key))
        }
        val zeroIndex = DetailRoute.Viewer(ViewerSource.ALBUM, 0, "bucket:1")
        assertEquals(zeroIndex, DetailRoute.fromKey(zeroIndex.key))
        assertEquals(
            DetailRoute.Viewer(ViewerSource.FAVORITES, Int.MAX_VALUE, null),
            DetailRoute.fromKey("viewer:FAVORITES:2147483647:"),
        )
        assertNull(DetailRoute.fromKey("viewer:PHOTOS:2147483648:"))
    }

    @Test
    fun albumKeysRoundTripEmptyAndColonBucketIds() {
        val empty = DetailRoute.Album("")
        assertEquals("album:", empty.key)
        assertEquals(empty, DetailRoute.fromKey("album:"))
        val colonOnly = DetailRoute.Album(":")
        assertEquals("album::", colonOnly.key)
        assertEquals(colonOnly, DetailRoute.fromKey("album::"))
        val colons = DetailRoute.Album("a:b:c")
        assertEquals(colons, DetailRoute.fromKey(colons.key))
    }

    @Test
    fun fromKeysRejectsInvalidDetailAtAnyPosition() {
        val validDetails = listOf("about", "album:b", "viewer:PHOTOS:0:")
        val invalid = "viewer:BOGUS:0:"
        for (position in 0..validDetails.size) {
            val keys = validDetails.toMutableList().apply { add(position, invalid) }
            assertNull("position=$position", NavState.fromKeys(listOf("photos") + keys))
        }
        assertNull(
            NavState.fromKeys(listOf("favorites", "about", "album:b", "viewer:PHOTOS:2147483648:")),
        )
    }

    @Test
    fun selectTopSameLevelClearsDetails() {
        val state = NavState(top = TopLevel.ALBUMS)
            .push(DetailRoute.Album("a"))
            .push(DetailRoute.Viewer(ViewerSource.ALBUM, 0, "a"))
        val switched = state.selectTop(TopLevel.ALBUMS)
        assertEquals(NavState(top = TopLevel.ALBUMS), switched)
        assertTrue(switched.details.isEmpty())
        assertNull(switched.currentDetail)
        assertFalse(switched.canGoBack)
    }
}
