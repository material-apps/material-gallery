package com.materialapps.gallery.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumsTest {

    private fun photo(
        id: Long,
        bucketId: String,
        bucketName: String,
        dateMillis: Long = 1_000L + id,
    ) = Photo(
        id = id,
        uri = photoContentUri(id),
        displayName = "p$id.jpg",
        dateMillis = dateMillis,
        widthPx = 10,
        heightPx = 10,
        sizeBytes = 100L,
        bucketId = bucketId,
        bucketName = bucketName,
        mimeType = "image/jpeg",
    )

    @Test
    fun emptyInputProducesNoAlbums() {
        assertEquals(emptyList<Album>(), buildAlbums(emptyList(), "Unknown"))
    }

    @Test
    fun groupsByBucketIdWithCountAndFirstPhotoAsCover() {
        val a1 = photo(1L, "a", "Camera")
        val b1 = photo(2L, "b", "Downloads")
        val a2 = photo(3L, "a", "Camera")
        val a3 = photo(4L, "a", "Camera")

        val albums = buildAlbums(listOf(a1, b1, a2, a3), "Unknown")
        assertEquals(2, albums.size)
        // Camera has count 3 > Downloads count 1.
        val camera = albums[0]
        assertEquals("a", camera.bucketId)
        assertEquals("Camera", camera.name)
        assertEquals(3, camera.count)
        assertEquals(a1, camera.cover)

        val downloads = albums[1]
        assertEquals("b", downloads.bucketId)
        assertEquals("Downloads", downloads.name)
        assertEquals(1, downloads.count)
        assertEquals(b1, downloads.cover)
    }

    @Test
    fun coverIsFirstPhotoInInputOrderEvenIfALaterPhotoIsNewer() {
        val older = photo(1L, "a", "Camera", dateMillis = 100L)
        val newer = photo(2L, "a", "Camera", dateMillis = 500L)
        val albums = buildAlbums(listOf(older, newer), "Unknown")
        assertEquals(older, albums.single().cover)
    }

    @Test
    fun blankBucketNameFallsBackToProvidedName() {
        val blank = photo(1L, "x", "")
        val whitespace = photo(2L, "y", "   ")
        val named = photo(3L, "z", "Named")
        val albums = buildAlbums(listOf(blank, whitespace, named), "Unknown album")
        val byId = albums.associateBy { it.bucketId }
        assertEquals("Unknown album", byId.getValue("x").name)
        assertEquals("Unknown album", byId.getValue("y").name)
        assertEquals("Named", byId.getValue("z").name)
    }

    @Test
    fun sortsByCountDescendingThenNameIgnoringCaseThenBucketId() {
        val photos = listOf(
            // count 1 groups: tie on name "beach" (case-insensitive), different case -> bucketId
            photo(1L, "b2", "beach"),
            photo(2L, "b10", "Beach"),
            photo(3L, "b3", "alpha"),
            // count 2 group named "Zoo"
            photo(4L, "zoo", "Zoo"),
            photo(5L, "zoo", "Zoo"),
            // count 1 group named "Beta"
            photo(6L, "beta", "Beta"),
        )
        val albums = buildAlbums(photos, "Unknown")
        assertEquals(
            listOf("zoo", "b3", "b10", "b2", "beta"),
            albums.map { it.bucketId },
        )
        assertEquals(listOf(2, 1, 1, 1, 1), albums.map { it.count })
    }

    @Test
    fun nameTieBreakIgnoresCase() {
        val photos = listOf(
            photo(1L, "b", "Beta"),
            photo(2L, "a", "alpha"),
            photo(3L, "c", "ALPHA"),
        )
        val albums = buildAlbums(photos, "Unknown")
        // "alpha" < "Beta" ignoring case; "a" < "c" tie-break.
        assertEquals(listOf("a", "c", "b"), albums.map { it.bucketId })
    }

    @Test
    fun photosInAlbumFiltersPreservingOrder() {
        val a1 = photo(1L, "a", "Camera")
        val b1 = photo(2L, "b", "Downloads")
        val a2 = photo(3L, "a", "Camera")
        val photos = listOf(a1, b1, a2)

        assertEquals(listOf(a1, a2), photosInAlbum(photos, "a"))
        assertEquals(listOf(b1), photosInAlbum(photos, "b"))
        assertTrue(photosInAlbum(photos, "missing").isEmpty())
        assertTrue(photosInAlbum(emptyList(), "a").isEmpty())
    }

    @Test
    fun albumNameComesFromCoverBucketNameNotLaterPhotos() {
        val cover = photo(1L, "a", "")
        val later = photo(2L, "a", "Named Later")
        val album = buildAlbums(listOf(cover, later), "Fallback").single()
        assertEquals("Fallback", album.name)
        assertEquals(2, album.count)
        assertEquals(cover, album.cover)
    }
}
