package com.materialapps.gallery.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads photo bitmaps from MediaStore with a small in-memory thumbnail cache.
 *
 * Thumbnails use the platform thumbnail provider on Android 10+ with a sampled-decode
 * fallback, and are cached in an [LruCache] sized from the heap limit. Full images are
 * sampled to [FullImageMaxPx] and never cached. EXIF orientation is applied after decode.
 */
class ImageLoader(private val contentResolver: ContentResolver) {

    private val cache = object : LruCache<String, Bitmap>(thumbnailCacheSizeKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    /**
     * Returns a thumbnail for [uri] at [targetPx], reusing the in-memory cache when present.
     * Returns null when the image cannot be loaded.
     */
    suspend fun loadThumbnail(uri: Uri, targetPx: Int = ThumbnailPx): Bitmap? {
        val key = cacheKey(uri, targetPx)
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it }
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    contentResolver.loadThumbnail(uri, Size(targetPx, targetPx), null)
                }.getOrNull() ?: decodeSampledBitmap(uri, targetPx)
            } else {
                decodeSampledBitmap(uri, targetPx)
            }
            if (bitmap != null) cache.put(key, bitmap)
            bitmap
        }
    }

    /** Returns a cached thumbnail synchronously, or null when it is not loaded yet. */
    fun cachedThumbnail(uri: Uri, targetPx: Int = ThumbnailPx): Bitmap? =
        cache.get(cacheKey(uri, targetPx))

    /** Decodes [uri] sampled to at most [maxPx] on its longer side, applying EXIF orientation. */
    suspend fun loadFullImage(uri: Uri, maxPx: Int = FullImageMaxPx): Bitmap? =
        withContext(Dispatchers.IO) {
            decodeSampledBitmap(uri, maxPx)
        }

    private fun decodeSampledBitmap(uri: Uri, maxPx: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return@runCatching null

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(width, height, maxPx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: return@runCatching null

        applyExifOrientation(uri, decoded)
    }.getOrNull()

    private fun applyExifOrientation(uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = readExifOrientation(uri)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true,
        )
        if (transformed !== bitmap) bitmap.recycle()
        return transformed
    }

    private fun readExifOrientation(uri: Uri): Int = runCatching {
        contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun cacheKey(uri: Uri, targetPx: Int): String = "$uri@$targetPx"

    companion object {
        const val ThumbnailPx = 320
        const val FullImageMaxPx = 1920

        private fun thumbnailCacheSizeKb(): Int =
            ((Runtime.getRuntime().maxMemory() / 1024L) / 8L)
                .coerceIn(4L * 1024L, 48L * 1024L)
                .toInt()
    }
}
