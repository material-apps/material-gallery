package com.materialapps.gallery.data

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val COLUMN_ID = "_id"
private const val COLUMN_DISPLAY_NAME = "_display_name"
private const val COLUMN_DATE_TAKEN = "datetaken"
private const val COLUMN_DATE_ADDED = "date_added"
private const val COLUMN_WIDTH = "width"
private const val COLUMN_HEIGHT = "height"
private const val COLUMN_SIZE = "_size"
private const val COLUMN_BUCKET_ID = "bucket_id"
private const val COLUMN_BUCKET_DISPLAY_NAME = "bucket_display_name"
private const val COLUMN_MIME_TYPE = "mime_type"

private val IMAGE_PROJECTION = arrayOf(
    COLUMN_ID,
    COLUMN_DISPLAY_NAME,
    COLUMN_DATE_TAKEN,
    COLUMN_DATE_ADDED,
    COLUMN_WIDTH,
    COLUMN_HEIGHT,
    COLUMN_SIZE,
    COLUMN_BUCKET_ID,
    COLUMN_BUCKET_DISPLAY_NAME,
    COLUMN_MIME_TYPE,
)

/**
 * Read-only MediaStore access for local photos.
 *
 * Runs the image query on [Dispatchers.IO] and maps rows through [photoFromColumns],
 * returning photos newest first. Permission checks belong to the caller: a SecurityException
 * from the query propagates unchanged.
 */
class GalleryRepository(private val contentResolver: ContentResolver) {

    suspend fun loadPhotos(): List<Photo> = withContext(Dispatchers.IO) {
        val collection = imageCollectionUri()
        val photos = mutableListOf<Photo>()
        contentResolver.query(collection, IMAGE_PROJECTION, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndex(COLUMN_ID)
            val displayNameIndex = cursor.getColumnIndex(COLUMN_DISPLAY_NAME)
            val dateTakenIndex = cursor.getColumnIndex(COLUMN_DATE_TAKEN)
            val dateAddedIndex = cursor.getColumnIndex(COLUMN_DATE_ADDED)
            val widthIndex = cursor.getColumnIndex(COLUMN_WIDTH)
            val heightIndex = cursor.getColumnIndex(COLUMN_HEIGHT)
            val sizeIndex = cursor.getColumnIndex(COLUMN_SIZE)
            val bucketIdIndex = cursor.getColumnIndex(COLUMN_BUCKET_ID)
            val bucketNameIndex = cursor.getColumnIndex(COLUMN_BUCKET_DISPLAY_NAME)
            val mimeTypeIndex = cursor.getColumnIndex(COLUMN_MIME_TYPE)

            while (cursor.moveToNext()) {
                photoFromColumns(
                    id = cursor.longOrNull(idIndex),
                    displayName = cursor.stringOrNull(displayNameIndex),
                    dateTakenMillis = cursor.longOrNull(dateTakenIndex),
                    dateAddedSeconds = cursor.longOrNull(dateAddedIndex),
                    width = cursor.intOrNull(widthIndex),
                    height = cursor.intOrNull(heightIndex),
                    sizeBytes = cursor.longOrNull(sizeIndex),
                    bucketId = cursor.stringOrNull(bucketIdIndex),
                    bucketName = cursor.stringOrNull(bucketNameIndex),
                    mimeType = cursor.stringOrNull(mimeTypeIndex),
                )?.let(photos::add)
            }
        }
        sortPhotosNewestFirst(photos)
    }

    @Suppress("DEPRECATION") // EXTERNAL_CONTENT_URI is the pre-Q collection URI.
    private fun imageCollectionUri(): Uri =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
}

private fun Cursor.stringOrNull(index: Int): String? =
    if (index >= 0 && !isNull(index)) getString(index) else null

private fun Cursor.longOrNull(index: Int): Long? =
    if (index >= 0 && !isNull(index)) getLong(index) else null

private fun Cursor.intOrNull(index: Int): Int? =
    if (index >= 0 && !isNull(index)) getInt(index) else null
