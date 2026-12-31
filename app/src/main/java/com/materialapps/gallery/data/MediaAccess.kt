package com.materialapps.gallery.data

enum class MediaAccess { FULL, PARTIAL, DENIED }

object MediaPermissions {
    const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
    const val READ_MEDIA_VISUAL_USER_SELECTED =
        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
    const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"

    /** Permissions to request for photo access on the given API level. */
    fun required(sdkInt: Int): List<String> = when {
        sdkInt >= 34 -> listOf(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED)
        sdkInt == 33 -> listOf(READ_MEDIA_IMAGES)
        else -> listOf(READ_EXTERNAL_STORAGE)
    }

    /** Maps granted photo-read permissions on the given API level to a [MediaAccess] state. */
    fun resolve(
        sdkInt: Int,
        hasReadImages: Boolean,
        hasVisualSelected: Boolean,
        hasLegacyRead: Boolean,
    ): MediaAccess = when {
        sdkInt >= 34 -> when {
            hasReadImages -> MediaAccess.FULL
            hasVisualSelected -> MediaAccess.PARTIAL
            else -> MediaAccess.DENIED
        }
        sdkInt == 33 -> if (hasReadImages) MediaAccess.FULL else MediaAccess.DENIED
        else -> if (hasLegacyRead) MediaAccess.FULL else MediaAccess.DENIED
    }
}
