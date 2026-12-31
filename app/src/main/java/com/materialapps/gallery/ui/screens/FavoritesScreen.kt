package com.materialapps.gallery.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.materialapps.gallery.R
import com.materialapps.gallery.data.GridSize
import com.materialapps.gallery.data.ImageLoader
import com.materialapps.gallery.data.MediaAccess
import com.materialapps.gallery.ui.PhotosState
import com.materialapps.gallery.ui.components.EmptyState
import com.materialapps.gallery.ui.components.ErrorState
import com.materialapps.gallery.ui.components.GalleryGridSpacing
import com.materialapps.gallery.ui.components.LoadingState
import com.materialapps.gallery.ui.components.PermissionRequired
import com.materialapps.gallery.ui.components.PhotoTile
import com.materialapps.gallery.ui.components.gridMinCellFor
import com.materialapps.gallery.ui.components.gridPinchToResize

/**
 * Favorites destination: dispatches on media access and [photosState] to the permission
 * prompt, loading/error/empty states, or the grid of photos whose ids are in [favoriteIds].
 * [onPhotoClick] receives the index of the tapped photo in the filtered favorites list.
 */
@Composable
fun FavoritesScreen(
    access: MediaAccess,
    photosState: PhotosState,
    favoriteIds: Set<Long>,
    images: ImageLoader,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onPhotoClick: (Int) -> Unit,
    gridSize: GridSize,
    onGridSizeChange: (GridSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (access == MediaAccess.DENIED) {
        PermissionRequired(
            onRequestAccess = onRequestAccess,
            onOpenSettings = onOpenSettings,
            modifier = modifier,
        )
    } else {
        when (photosState) {
            PhotosState.Idle,
            PhotosState.Loading -> LoadingState(modifier = modifier)

            PhotosState.Error -> ErrorState(
                titleRes = R.string.photos_load_error_title,
                bodyRes = R.string.photos_load_error_body,
                onRetry = onRetry,
                modifier = modifier,
            )

            is PhotosState.Ready -> {
                val favorites = remember(photosState.photos, favoriteIds) {
                    photosState.photos.filter { it.id in favoriteIds }
                }
                if (favorites.isEmpty()) {
                    EmptyState(
                        iconRes = R.drawable.ic_favorite,
                        titleRes = R.string.favorites_empty_title,
                        bodyRes = R.string.favorites_empty_body,
                        modifier = modifier,
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = gridMinCellFor(gridSize)),
                        modifier = modifier
                            .fillMaxSize()
                            .gridPinchToResize { larger ->
                                val next = if (larger) gridSize.larger() else gridSize.smaller()
                                if (next != gridSize) onGridSizeChange(next)
                            },
                        horizontalArrangement = Arrangement.spacedBy(GalleryGridSpacing),
                        verticalArrangement = Arrangement.spacedBy(GalleryGridSpacing),
                    ) {
                        itemsIndexed(
                            items = favorites,
                            key = { _, photo -> photo.id },
                        ) { index, photo ->
                            PhotoTile(
                                photo = photo,
                                images = images,
                                onClick = { onPhotoClick(index) },
                            )
                        }
                    }
                }
            }
        }
    }
}
