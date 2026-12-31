package com.materialapps.gallery.data

data class Album(
    val bucketId: String,
    val name: String,
    val count: Int,
    val cover: Photo,
)

/**
 * Groups photos into albums by `bucketId`. The album cover is the first photo of the bucket
 * in input order, counts are bucket sizes, and albums sort by count descending, then name
 * ascending ignoring case, then bucketId ascending.
 */
fun buildAlbums(photos: List<Photo>, fallbackName: String): List<Album> {
    if (photos.isEmpty()) return emptyList()

    val buckets = LinkedHashMap<String, MutableList<Photo>>()
    for (photo in photos) {
        buckets.getOrPut(photo.bucketId) { mutableListOf() }.add(photo)
    }

    return buckets.map { (bucketId, items) ->
        val cover = items.first()
        Album(
            bucketId = bucketId,
            name = cover.bucketName.ifBlank { fallbackName },
            count = items.size,
            cover = cover,
        )
    }.sortedWith(
        compareByDescending<Album> { it.count }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            .thenBy { it.bucketId },
    )
}

/** Photos of the given [bucketId], preserving input order. */
fun photosInAlbum(photos: List<Photo>, bucketId: String): List<Photo> =
    photos.filter { it.bucketId == bucketId }
