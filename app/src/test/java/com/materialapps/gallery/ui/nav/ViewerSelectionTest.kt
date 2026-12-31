package com.materialapps.gallery.ui.nav

import com.materialapps.gallery.data.Photo
import com.materialapps.gallery.data.photoContentUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerSelectionTest {

    private fun photo(id: Long, bucketId: String) = Photo(
        id = id,
        uri = photoContentUri(id),
        displayName = "p$id.jpg",
        dateMillis = 1_000L + id,
        widthPx = 10,
        heightPx = 10,
        sizeBytes = 100L,
        bucketId = bucketId,
        bucketName = "Bucket $bucketId",
        mimeType = "image/jpeg",
    )

    private val p1 = photo(1L, "camera")
    private val p2 = photo(2L, "screenshots")
    private val p3 = photo(3L, "camera")
    private val p4 = photo(4L, "downloads")
    private val photos = listOf(p1, p2, p3, p4)

    @Test
    fun photosSourceReturnsAllPhotosInOrder() {
        assertEquals(photos, viewerPhotos(ViewerSource.PHOTOS, photos, setOf(2L, 4L), "camera"))
        assertEquals(photos, viewerPhotos(ViewerSource.PHOTOS, photos, emptySet(), null))
    }

    @Test
    fun favoritesSourceFiltersByMembershipPreservingOrder() {
        assertEquals(
            listOf(p1, p3, p4),
            viewerPhotos(ViewerSource.FAVORITES, photos, setOf(4L, 1L, 3L), null),
        )
        assertEquals(
            listOf(p2),
            viewerPhotos(ViewerSource.FAVORITES, photos, setOf(2L), "camera"),
        )
    }

    @Test
    fun favoritesSourceIgnoresUnknownIdsAndEmptySets() {
        assertEquals(
            listOf(p2, p4),
            viewerPhotos(ViewerSource.FAVORITES, photos, setOf(99L, 100L, 4L, 2L, 98L), null),
        )
        assertTrue(viewerPhotos(ViewerSource.FAVORITES, photos, emptySet(), null).isEmpty())
    }

    @Test
    fun albumSourceFiltersByBucketIdPreservingOrder() {
        assertEquals(
            listOf(p1, p3),
            viewerPhotos(ViewerSource.ALBUM, photos, setOf(2L, 4L), "camera"),
        )
        assertEquals(
            listOf(p2),
            viewerPhotos(ViewerSource.ALBUM, photos, emptySet(), "screenshots"),
        )
    }

    @Test
    fun albumSourceWithUnknownOrNullOrEmptyAlbumReturnsEmpty() {
        assertTrue(viewerPhotos(ViewerSource.ALBUM, photos, setOf(1L, 2L), "missing").isEmpty())
        assertTrue(viewerPhotos(ViewerSource.ALBUM, photos, setOf(1L, 2L), null).isEmpty())
        assertTrue(viewerPhotos(ViewerSource.ALBUM, photos, setOf(1L, 2L), "").isEmpty())
    }

    @Test
    fun emptyPhotosReturnsEmptyForEverySource() {
        assertTrue(viewerPhotos(ViewerSource.PHOTOS, emptyList(), setOf(1L), "camera").isEmpty())
        assertTrue(viewerPhotos(ViewerSource.FAVORITES, emptyList(), setOf(1L), null).isEmpty())
        assertTrue(viewerPhotos(ViewerSource.ALBUM, emptyList(), setOf(1L), "camera").isEmpty())
    }

    @Test
    fun albumSourceWithBlankAlbumIdMatchesBlankBucketPhotos() {
        val blank1 = photo(10L, "")
        val named = photo(11L, "camera")
        val blank2 = photo(12L, "")
        val mixed = listOf(blank1, named, blank2)

        assertEquals(
            listOf(blank1, blank2),
            viewerPhotos(ViewerSource.ALBUM, mixed, setOf(11L), ""),
        )
        assertEquals(
            mixed,
            viewerPhotos(ViewerSource.PHOTOS, mixed, setOf(11L), ""),
        )
        assertTrue(viewerPhotos(ViewerSource.ALBUM, mixed, setOf(10L, 12L), null).isEmpty())
    }
}
