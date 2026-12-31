package com.materialapps.gallery.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.materialapps.gallery.R
import com.materialapps.gallery.data.GridSize
import com.materialapps.gallery.data.ImageLoader
import com.materialapps.gallery.data.MediaAccess
import com.materialapps.gallery.data.Photo
import com.materialapps.gallery.data.photosInAlbum
import com.materialapps.gallery.ui.PhotosState
import com.materialapps.gallery.ui.components.ErrorState
import com.materialapps.gallery.ui.components.GalleryGridSpacing
import com.materialapps.gallery.ui.components.LoadingState
import com.materialapps.gallery.ui.components.PermissionRequired
import com.materialapps.gallery.ui.components.PhotoTile
import com.materialapps.gallery.ui.components.gridMinCellFor
import com.materialapps.gallery.ui.components.gridPinchToResize

/**
 * Album detail: a detail route with a back-arrow top app bar titled by the album name and a
 * grid of the album's photos. [onPhotoClick] receives the index of the tapped photo within
 * the album's photo list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    albumId: String,
    access: MediaAccess,
    photosState: PhotosState,
    images: ImageLoader,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onPhotoClick: (Int) -> Unit,
    onBack: () -> Unit,
    gridSize: GridSize,
    onGridSizeChange: (GridSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    val unknownName = stringResource(R.string.album_unknown_name)
    val readyPhotos = (photosState as? PhotosState.Ready)?.photos.orEmpty()
    val albumPhotos = remember(readyPhotos, albumId) {
        photosInAlbum(readyPhotos, albumId)
    }
    val albumName = albumPhotos.firstOrNull()?.bucketName?.ifBlank { unknownName } ?: unknownName

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = albumName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.nav_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        AlbumDetailContent(
            albumId = albumId,
            access = access,
            photosState = photosState,
            images = images,
            onRequestAccess = onRequestAccess,
            onOpenSettings = onOpenSettings,
            onRetry = onRetry,
            onPhotoClick = onPhotoClick,
            gridSize = gridSize,
            onGridSizeChange = onGridSizeChange,
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        )
    }
}

/**
 * Album detail body shared by [AlbumDetailScreen] and the two-pane [AlbumsTwoPane] right
 * pane. When [showTitle] is true and the album exists (photos are `Ready` and the album has
 * photos) a `titleLarge` album name header is shown above the grid; otherwise the content
 * renders directly with [modifier].
 */
@Composable
internal fun AlbumDetailContent(
    albumId: String,
    access: MediaAccess,
    photosState: PhotosState,
    images: ImageLoader,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onPhotoClick: (Int) -> Unit,
    gridSize: GridSize,
    onGridSizeChange: (GridSize) -> Unit,
    modifier: Modifier = Modifier,
    showTitle: Boolean = false,
) {
    val unknownName = stringResource(R.string.album_unknown_name)
    val readyPhotos = (photosState as? PhotosState.Ready)?.photos.orEmpty()
    val albumPhotos = remember(readyPhotos, albumId) {
        photosInAlbum(readyPhotos, albumId)
    }
    val albumName = albumPhotos.firstOrNull()?.bucketName?.ifBlank { unknownName } ?: unknownName

    if (showTitle && photosState is PhotosState.Ready && albumPhotos.isNotEmpty()) {
        Column(modifier = modifier.fillMaxSize()) {
            Text(
                text = albumName,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
                    .semantics { heading() },
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                AlbumDetailBody(
                    albumPhotos = albumPhotos,
                    access = access,
                    photosState = photosState,
                    images = images,
                    onRequestAccess = onRequestAccess,
                    onOpenSettings = onOpenSettings,
                    onRetry = onRetry,
                    onPhotoClick = onPhotoClick,
                    gridSize = gridSize,
                    onGridSizeChange = onGridSizeChange,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    } else {
        AlbumDetailBody(
            albumPhotos = albumPhotos,
            access = access,
            photosState = photosState,
            images = images,
            onRequestAccess = onRequestAccess,
            onOpenSettings = onOpenSettings,
            onRetry = onRetry,
            onPhotoClick = onPhotoClick,
            gridSize = gridSize,
            onGridSizeChange = onGridSizeChange,
            modifier = modifier,
        )
    }
}

/** Access and [photosState] dispatch shared by both album detail layouts. */
@Composable
private fun AlbumDetailBody(
    albumPhotos: List<Photo>,
    access: MediaAccess,
    photosState: PhotosState,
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

            is PhotosState.Ready -> if (albumPhotos.isEmpty()) {
                Box(
                    modifier = modifier,
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.album_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = gridMinCellFor(gridSize)),
                    modifier = modifier.gridPinchToResize { larger ->
                        val next = if (larger) gridSize.larger() else gridSize.smaller()
                        if (next != gridSize) onGridSizeChange(next)
                    },
                    horizontalArrangement = Arrangement.spacedBy(GalleryGridSpacing),
                    verticalArrangement = Arrangement.spacedBy(GalleryGridSpacing),
                ) {
                    itemsIndexed(
                        items = albumPhotos,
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
