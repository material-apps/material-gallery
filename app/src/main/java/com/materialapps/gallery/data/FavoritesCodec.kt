package com.materialapps.gallery.data

/** Persists a set of favorite photo ids as a comma-separated list of positive longs. */
object FavoritesCodec {

    fun decode(raw: String?): Set<Long> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it > 0L }
            .toSet()
    }

    fun encode(ids: Set<Long>): String =
        ids.filter { it > 0L }.sorted().joinToString(",")
}
