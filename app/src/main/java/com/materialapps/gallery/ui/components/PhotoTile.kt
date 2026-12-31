package com.materialapps.gallery.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.materialapps.gallery.R
import com.materialapps.gallery.data.GridSize
import com.materialapps.gallery.data.ImageLoader
import com.materialapps.gallery.data.Photo

/**
 * Layout metric: minimum width of a photo grid cell for the chosen [GridSize] (SMALL 80dp,
 * MEDIUM 108dp, LARGE 140dp). Adaptive photo grids size their columns from this so tiles
 * stay square and readable at any window width. Not an M3 theme token; recorded in
 * docs/style-notes.md.
 */
fun gridMinCellFor(size: GridSize): Dp = size.minCellDp.dp

/**
 * Layout metric: gap between photo grid cells and rows. Not an M3 theme token; recorded in
 * docs/style-notes.md.
 */
val GalleryGridSpacing = 2.dp

/**
 * Square, tappable photo grid cell backed by the tonal `surfaceContainerHighest` placeholder
 * surface. The stock bounded ripple is clipped to the cell bounds.
 */
@Composable
fun PhotoTile(
    photo: Photo,
    images: ImageLoader,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes placeholderIconRes: Int = R.drawable.ic_broken_image,
) {
    val description = stringResource(R.string.photo_content_description, photo.displayName)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        AsyncThumbnail(
            photo = photo,
            images = images,
            modifier = Modifier.fillMaxSize(),
            placeholderIconRes = placeholderIconRes,
            contentDescription = null,
        )
    }
}

/** Internal load state for [AsyncThumbnail]. */
private sealed interface ThumbState {
    data object Loading : ThumbState
    data class Loaded(val bitmap: Bitmap) : ThumbState
    data object Failed : ThumbState
}

/**
 * Loads and renders the thumbnail for [photo] through [images], showing a broken-image
 * placeholder icon when the thumbnail cannot be loaded and leaving the placeholder surface
 * visible while loading.
 */
@Composable
fun AsyncThumbnail(
    photo: Photo,
    images: ImageLoader,
    modifier: Modifier = Modifier,
    @DrawableRes placeholderIconRes: Int = R.drawable.ic_broken_image,
    contentDescription: String? = null,
) {
    val uri = remember(photo.uri) { Uri.parse(photo.uri) }
    val state by produceState<ThumbState>(
        initialValue = images.cachedThumbnail(uri)?.let { ThumbState.Loaded(it) }
            ?: ThumbState.Loading,
        key1 = photo.id,
    ) {
        val cached = images.cachedThumbnail(uri)
        if (cached != null) {
            value = ThumbState.Loaded(cached)
            return@produceState
        }
        value = ThumbState.Loading
        val bitmap = images.loadThumbnail(uri)
        value = if (bitmap != null) ThumbState.Loaded(bitmap) else ThumbState.Failed
    }

    when (val current = state) {
        is ThumbState.Loaded -> {
            val imageBitmap = remember(current.bitmap) { current.bitmap.asImageBitmap() }
            Image(
                bitmap = imageBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier,
            )
        }

        ThumbState.Failed -> Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(placeholderIconRes),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ThumbState.Loading -> Box(modifier = modifier)
    }
}
