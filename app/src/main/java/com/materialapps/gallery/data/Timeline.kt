package com.materialapps.gallery.data

import java.time.Instant
import java.time.ZoneId

data class MonthSection(
    val year: Int,
    val month: Int,
    val photos: List<Photo>,
)

/**
 * Groups photos into calendar-month sections (in [zone]) preserving input order. Input is
 * expected newest-first, so sections come out newest-first. Undated photos
 * (`dateMillis <= 0`) are collected into a single final section with year 0, month 0.
 */
fun buildTimeline(photos: List<Photo>, zone: ZoneId): List<MonthSection> {
    if (photos.isEmpty()) return emptyList()

    val grouped = LinkedHashMap<Pair<Int, Int>, MutableList<Photo>>()
    val undated = mutableListOf<Photo>()

    for (photo in photos) {
        if (photo.dateMillis <= 0L) {
            undated.add(photo)
            continue
        }
        val date = Instant.ofEpochMilli(photo.dateMillis).atZone(zone)
        val key = date.year to date.monthValue
        grouped.getOrPut(key) { mutableListOf() }.add(photo)
    }

    val sections = grouped.map { (key, items) ->
        MonthSection(year = key.first, month = key.second, photos = items)
    }.toMutableList()

    if (undated.isNotEmpty()) {
        sections.add(MonthSection(year = 0, month = 0, photos = undated))
    }
    return sections
}
