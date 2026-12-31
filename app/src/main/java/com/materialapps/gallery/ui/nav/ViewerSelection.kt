package com.materialapps.gallery.ui.nav

import com.materialapps.gallery.data.Photo
import com.materialapps.gallery.data.photosInAlbum

/**
 * Resolves the ordered list of photos the viewer pages through for [source].
 *
 * - [ViewerSource.PHOTOS]: all timeline photos as-is.
 * - [ViewerSource.FAVORITES]: photos whose id is in [favoriteIds].
 * - [ViewerSource.ALBUM]: photos in [albumId] (empty when [albumId] is null).
 *
 * Input order is preserved in every case.
 */
fun viewerPhotos(
    source: ViewerSource,
    photos: List<Photo>,
    favoriteIds: Set<Long>,
    albumId: String?,
): List<Photo> = when (source) {
    ViewerSource.PHOTOS -> photos
    ViewerSource.FAVORITES -> photos.filter { it.id in favoriteIds }
    ViewerSource.ALBUM -> if (albumId == null) emptyList() else photosInAlbum(photos, albumId)
}
