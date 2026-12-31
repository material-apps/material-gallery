package com.materialapps.gallery.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoMappingTest {

    private fun columns(
        id: Long? = 1L,
        displayName: String? = "IMG_0001.jpg",
        dateTakenMillis: Long? = 1_700_000_000_000L,
        dateAddedSeconds: Long? = 1_600_000_000L,
        width: Int? = 400,
        height: Int? = 300,
        sizeBytes: Long? = 12_345L,
        bucketId: String? = "-100",
        bucketName: String? = "Camera",
        mimeType: String? = "image/jpeg",
    ): Photo? = photoFromColumns(
        id = id,
        displayName = displayName,
        dateTakenMillis = dateTakenMillis,
        dateAddedSeconds = dateAddedSeconds,
        width = width,
        height = height,
        sizeBytes = sizeBytes,
        bucketId = bucketId,
        bucketName = bucketName,
        mimeType = mimeType,
    )

    @Test
    fun mapsAllColumnsAndBuildsContentUri() {
        assertEquals("media", MEDIA_AUTHORITY)
        assertEquals("content://media/external/images/media/42", photoContentUri(42L))

        val photo = columns(id = 42L)
        val expected = Photo(
            id = 42L,
            uri = "content://media/external/images/media/42",
            displayName = "IMG_0001.jpg",
            dateMillis = 1_700_000_000_000L,
            widthPx = 400,
            heightPx = 300,
            sizeBytes = 12_345L,
            bucketId = "-100",
            bucketName = "Camera",
            mimeType = "image/jpeg",
        )
        assertEquals(expected, photo)
    }

    @Test
    fun nullIdReturnsNull() {
        assertNull(columns(id = null))
    }

    @Test
    fun nonPositiveIdReturnsNull() {
        assertNull(columns(id = 0L))
        assertNull(columns(id = -1L))
        assertNull(columns(id = Long.MIN_VALUE))
    }

    @Test
    fun dateTakenTakesPrecedenceOverDateAdded() {
        val photo = columns(dateTakenMillis = 1_700_000_000_000L, dateAddedSeconds = 1_600_000_000L)
        assertEquals(1_700_000_000_000L, photo!!.dateMillis)
    }

    @Test
    fun missingOrNonPositiveDateTakenFallsBackToDateAddedSeconds() {
        assertEquals(1_600_000_000_000L, columns(dateTakenMillis = null)!!.dateMillis)
        assertEquals(1_600_000_000_000L, columns(dateTakenMillis = 0L)!!.dateMillis)
        assertEquals(1_600_000_000_000L, columns(dateTakenMillis = -5L)!!.dateMillis)
        assertEquals(1_000L, columns(dateTakenMillis = null, dateAddedSeconds = 1L)!!.dateMillis)
    }

    @Test
    fun zeroDateAddedDoesNotWinOverDateTaken() {
        val photo = columns(dateTakenMillis = 1_700_000_000_000L, dateAddedSeconds = 0L)
        assertEquals(1_700_000_000_000L, photo!!.dateMillis)
    }

    @Test
    fun noUsableDateBecomesZero() {
        assertEquals(0L, columns(dateTakenMillis = null, dateAddedSeconds = null)!!.dateMillis)
        assertEquals(0L, columns(dateTakenMillis = 0L, dateAddedSeconds = 0L)!!.dateMillis)
        assertEquals(0L, columns(dateTakenMillis = -1L, dateAddedSeconds = -1L)!!.dateMillis)
    }

    @Test
    fun dateAddedOverflowIsGuarded() {
        assertEquals(
            0L,
            columns(dateTakenMillis = null, dateAddedSeconds = Long.MAX_VALUE)!!.dateMillis,
        )
        assertEquals(
            0L,
            columns(dateTakenMillis = null, dateAddedSeconds = Long.MAX_VALUE / 1000L + 1L)!!.dateMillis,
        )
        val maxSafeSeconds = Long.MAX_VALUE / 1000L
        assertEquals(
            maxSafeSeconds * 1000L,
            columns(dateTakenMillis = null, dateAddedSeconds = maxSafeSeconds)!!.dateMillis,
        )
    }

    @Test
    fun negativeOrNullDimensionsAndSizeAreCoercedToZero() {
        val photo = columns(width = -10, height = null, sizeBytes = -1L)!!
        assertEquals(0, photo.widthPx)
        assertEquals(0, photo.heightPx)
        assertEquals(0L, photo.sizeBytes)

        val nulls = columns(width = null, height = -3, sizeBytes = null)!!
        assertEquals(0, nulls.widthPx)
        assertEquals(0, nulls.heightPx)
        assertEquals(0L, nulls.sizeBytes)
    }

    @Test
    fun nullAndBlankStringsDefaultToEmpty() {
        val photo = columns(
            displayName = null,
            bucketId = null,
            bucketName = null,
            mimeType = null,
        )!!
        assertEquals("", photo.displayName)
        assertEquals("", photo.bucketId)
        assertEquals("", photo.bucketName)
        assertEquals("", photo.mimeType)

        val empty = columns(
            displayName = "",
            bucketId = "",
            bucketName = "",
            mimeType = "",
        )!!
        assertEquals("", empty.displayName)
        assertEquals("", empty.bucketId)
        assertEquals("", empty.bucketName)
        assertEquals("", empty.mimeType)
    }

    @Test
    fun sortOrdersNewestFirstAndBreaksTiesByIdDescending() {
        fun photo(id: Long, dateMillis: Long) = Photo(
            id = id,
            uri = photoContentUri(id),
            displayName = "p$id",
            dateMillis = dateMillis,
            widthPx = 1,
            heightPx = 1,
            sizeBytes = 1L,
            bucketId = "b",
            bucketName = "B",
            mimeType = "image/jpeg",
        )

        val input = listOf(
            photo(1L, 100L),
            photo(5L, 300L),
            photo(3L, 300L),
            photo(4L, 200L),
            photo(2L, 300L),
            photo(6L, 0L),
        )
        val sorted = sortPhotosNewestFirst(input)
        assertEquals(listOf(5L, 3L, 2L, 4L, 1L, 6L), sorted.map { it.id })
        // Input list is not mutated.
        assertEquals(listOf(1L, 5L, 3L, 4L, 2L, 6L), input.map { it.id })
    }

    @Test
    fun sortHandlesEmptyAndSingleLists() {
        assertEquals(emptyList<Photo>(), sortPhotosNewestFirst(emptyList()))
        val only = columns(id = 9L)!!
        assertEquals(listOf(only), sortPhotosNewestFirst(listOf(only)))
    }

    @Test
    fun sortLeavesAlreadySortedInputUnchanged() {
        fun photo(id: Long, dateMillis: Long) = Photo(
            id = id,
            uri = photoContentUri(id),
            displayName = "p$id",
            dateMillis = dateMillis,
            widthPx = 1,
            heightPx = 1,
            sizeBytes = 1L,
            bucketId = "b",
            bucketName = "B",
            mimeType = "image/jpeg",
        )

        val sorted = listOf(
            photo(5L, 300L),
            photo(3L, 300L),
            photo(4L, 200L),
            photo(1L, 100L),
            photo(6L, 0L),
        )
        val result = sortPhotosNewestFirst(sorted)
        assertEquals(sorted, result)
        assertEquals(listOf(5L, 3L, 4L, 1L, 6L), result.map { it.id })
    }
}
