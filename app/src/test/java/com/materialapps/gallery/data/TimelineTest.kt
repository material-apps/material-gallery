package com.materialapps.gallery.data

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineTest {

    private val utc = ZoneId.of("UTC")
    private val tokyo = ZoneId.of("Asia/Tokyo")

    private fun photo(id: Long, dateMillis: Long) = Photo(
        id = id,
        uri = photoContentUri(id),
        displayName = "p$id.jpg",
        dateMillis = dateMillis,
        widthPx = 10,
        heightPx = 10,
        sizeBytes = 100L,
        bucketId = "b1",
        bucketName = "Bucket",
        mimeType = "image/jpeg",
    )

    private fun millis(iso: String): Long = Instant.parse(iso).toEpochMilli()

    @Test
    fun emptyInputProducesNoSections() {
        assertEquals(emptyList<MonthSection>(), buildTimeline(emptyList(), utc))
        assertEquals(emptyList<MonthSection>(), buildTimeline(emptyList(), tokyo))
    }

    @Test
    fun singlePhotoProducesSingleSection() {
        val p = photo(1L, millis("2026-03-15T12:00:00Z"))
        val sections = buildTimeline(listOf(p), utc)
        assertEquals(
            listOf(MonthSection(year = 2026, month = 3, photos = listOf(p))),
            sections,
        )
    }

    @Test
    fun groupsByCalendarMonthIncludingYearBoundaries() {
        val dec = photo(1L, millis("2025-12-20T10:00:00Z"))
        val jan = photo(2L, millis("2026-01-10T10:00:00Z"))
        val feb = photo(3L, millis("2026-02-05T10:00:00Z"))
        val sections = buildTimeline(listOf(feb, jan, dec), utc)
        assertEquals(listOf(2026 to 2, 2026 to 1, 2025 to 12), sections.map { it.year to it.month })
        assertEquals(listOf(feb), sections[0].photos)
        assertEquals(listOf(jan), sections[1].photos)
        assertEquals(listOf(dec), sections[2].photos)
    }

    @Test
    fun sectionsFollowFirstAppearanceOrderAndMergeInterleavedPhotos() {
        val febNewest = photo(1L, millis("2026-02-20T10:00:00Z"))
        val janNewer = photo(2L, millis("2026-01-25T10:00:00Z"))
        val febOlder = photo(3L, millis("2026-02-01T10:00:00Z"))
        val janOlder = photo(4L, millis("2026-01-02T10:00:00Z"))

        val sections = buildTimeline(listOf(febNewest, janNewer, febOlder, janOlder), utc)
        assertEquals(listOf(2026 to 2, 2026 to 1), sections.map { it.year to it.month })
        // Input order preserved within each section.
        assertEquals(listOf(febNewest, febOlder), sections[0].photos)
        assertEquals(listOf(janNewer, janOlder), sections[1].photos)
    }

    @Test
    fun zoneBoundaryChangesMonthAndSectionMembership() {
        val p = photo(1L, millis("2026-01-31T23:30:00Z"))
        val utcSections = buildTimeline(listOf(p), utc)
        assertEquals(1, utcSections.size)
        assertEquals(2026, utcSections[0].year)
        assertEquals(1, utcSections[0].month)

        val tokyoSections = buildTimeline(listOf(p), tokyo)
        assertEquals(1, tokyoSections.size)
        assertEquals(2026, tokyoSections[0].year)
        assertEquals(2, tokyoSections[0].month)
    }

    @Test
    fun zoneCanSplitTwoPhotosIntoDifferentSections() {
        val lateJan = photo(1L, millis("2026-01-31T23:30:00Z"))
        val earlyJan = photo(2L, millis("2026-01-31T14:30:00Z"))
        // Both are January in UTC...
        val utcSections = buildTimeline(listOf(lateJan, earlyJan), utc)
        assertEquals(1, utcSections.size)
        assertEquals(listOf(1L, 2L), utcSections[0].photos.map { it.id })

        // ...but Tokyo sees Feb 1 08:30 and Jan 31 23:30, two separate months.
        val tokyoSections = buildTimeline(listOf(lateJan, earlyJan), tokyo)
        assertEquals(2, tokyoSections.size)
        assertEquals(2026 to 2, tokyoSections[0].year to tokyoSections[0].month)
        assertEquals(listOf(1L), tokyoSections[0].photos.map { it.id })
        assertEquals(2026 to 1, tokyoSections[1].year to tokyoSections[1].month)
        assertEquals(listOf(2L), tokyoSections[1].photos.map { it.id })
    }

    @Test
    fun yearBoundaryInTokyoMovesToNextYear() {
        val p = photo(1L, millis("2025-12-31T16:00:00Z"))
        val utcSections = buildTimeline(listOf(p), utc)
        assertEquals(2025 to 12, utcSections[0].year to utcSections[0].month)
        val tokyoSections = buildTimeline(listOf(p), tokyo)
        assertEquals(2026 to 1, tokyoSections[0].year to tokyoSections[0].month)
    }

    @Test
    fun undatedPhotosGoIntoOneFinalSectionEvenWhenTheyAppearFirst() {
        val undated1 = photo(1L, 0L)
        val dated = photo(2L, millis("2026-05-10T10:00:00Z"))
        val undated2 = photo(3L, -500L)
        val sections = buildTimeline(listOf(undated1, dated, undated2), utc)
        assertEquals(2, sections.size)
        assertEquals(2026 to 5, sections[0].year to sections[0].month)
        assertEquals(listOf(dated), sections[0].photos)
        assertEquals(0 to 0, sections[1].year to sections[1].month)
        assertEquals(listOf(undated1, undated2), sections[1].photos)
    }

    @Test
    fun undatedOnlyInputProducesSingleZeroSection() {
        val a = photo(1L, 0L)
        val b = photo(2L, -1L)
        val sections = buildTimeline(listOf(a, b), utc)
        assertEquals(1, sections.size)
        assertEquals(0, sections[0].year)
        assertEquals(0, sections[0].month)
        assertEquals(listOf(a, b), sections[0].photos)
    }

    @Test
    fun sectionsAllHavePositivePhotosExceptOptionalFinalUndatedSection() {
        val photos = listOf(
            photo(1L, millis("2026-05-10T10:00:00Z")),
            photo(2L, 0L),
            photo(3L, millis("2026-04-10T10:00:00Z")),
        )
        val sections = buildTimeline(photos, utc)
        assertEquals(3, sections.size)
        val last = sections.last()
        assertEquals(0, last.year)
        assertEquals(0, last.month)
        assertTrue(sections.dropLast(1).all { it.year > 0 && it.month in 1..12 })
    }

    @Test
    fun sameInstantMapsToDifferentMonthsAcrossZones() {
        val losAngeles = ZoneId.of("America/Los_Angeles")
        val p = photo(1L, millis("2026-01-01T00:30:00Z"))
        val utcSections = buildTimeline(listOf(p), utc)
        assertEquals(
            listOf(MonthSection(year = 2026, month = 1, photos = listOf(p))),
            utcSections,
        )
        val laSections = buildTimeline(listOf(p), losAngeles)
        assertEquals(
            listOf(MonthSection(year = 2025, month = 12, photos = listOf(p))),
            laSections,
        )
    }

    @Test
    fun undatedPhotosAtFrontMiddleAndEndKeepOrderInFinalSection() {
        val u1 = photo(1L, 0L)
        val d1 = photo(2L, millis("2026-05-10T10:00:00Z"))
        val u2 = photo(3L, -1L)
        val d2 = photo(4L, millis("2026-04-10T10:00:00Z"))
        val u3 = photo(5L, 0L)

        val sections = buildTimeline(listOf(u1, d1, u2, d2, u3), utc)
        assertEquals(listOf(2026 to 5, 2026 to 4, 0 to 0), sections.map { it.year to it.month })
        assertEquals(listOf(d1), sections[0].photos)
        assertEquals(listOf(d2), sections[1].photos)
        assertEquals(listOf(u1, u2, u3), sections.last().photos)
        assertEquals(0 to 0, sections.last().let { it.year to it.month })
    }

    @Test
    fun exactMonthBoundaryInstantStartsNewMonth() {
        val before = photo(1L, millis("2026-02-28T23:59:59.999Z"))
        val boundary = photo(2L, millis("2026-03-01T00:00:00Z"))
        val beforeSections = buildTimeline(listOf(before), utc)
        assertEquals(2026 to 2, beforeSections[0].year to beforeSections[0].month)
        val boundarySections = buildTimeline(listOf(boundary), utc)
        assertEquals(2026 to 3, boundarySections[0].year to boundarySections[0].month)
        assertEquals(listOf(boundary), boundarySections[0].photos)
    }
}
