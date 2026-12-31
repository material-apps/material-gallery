package com.materialapps.gallery.data

const val MEDIA_AUTHORITY = "media"

fun photoContentUri(id: Long): String = "content://media/external/images/media/$id"

data class Photo(
    val id: Long,
    val uri: String,
    val displayName: String,
    val dateMillis: Long,
    val widthPx: Int,
    val heightPx: Int,
    val sizeBytes: Long,
    val bucketId: String,
    val bucketName: String,
    val mimeType: String,
)

/**
 * Builds a [Photo] from MediaStore columns, returning null when the row has no usable id.
 * Uses DATE_TAKEN when positive, otherwise DATE_ADDED seconds converted to milliseconds;
 * dates with no usable value become 0 (undated).
 */
fun photoFromColumns(
    id: Long?,
    displayName: String?,
    dateTakenMillis: Long?,
    dateAddedSeconds: Long?,
    width: Int?,
    height: Int?,
    sizeBytes: Long?,
    bucketId: String?,
    bucketName: String?,
    mimeType: String?,
): Photo? {
    if (id == null || id <= 0L) return null
    val dateMillis = when {
        dateTakenMillis != null && dateTakenMillis > 0L -> dateTakenMillis
        dateAddedSeconds != null && dateAddedSeconds > 0L -> {
            if (dateAddedSeconds <= Long.MAX_VALUE / 1000L) dateAddedSeconds * 1000L else 0L
        }
        else -> 0L
    }
    return Photo(
        id = id,
        uri = photoContentUri(id),
        displayName = displayName.orEmpty(),
        dateMillis = dateMillis,
        widthPx = (width ?: 0).coerceAtLeast(0),
        heightPx = (height ?: 0).coerceAtLeast(0),
        sizeBytes = (sizeBytes ?: 0L).coerceAtLeast(0L),
        bucketId = bucketId.orEmpty(),
        bucketName = bucketName.orEmpty(),
        mimeType = mimeType.orEmpty(),
    )
}

/** Orders photos newest first, breaking equal-date ties by id descending. */
fun sortPhotosNewestFirst(photos: List<Photo>): List<Photo> =
    photos.sortedWith(compareByDescending<Photo> { it.dateMillis }.thenByDescending { it.id })
