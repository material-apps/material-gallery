package com.materialapps.gallery.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.materialapps.gallery.R
import com.materialapps.gallery.data.GridSize
import com.materialapps.gallery.data.ImageLoader
import com.materialapps.gallery.data.MediaAccess
import com.materialapps.gallery.ui.PhotosState

/** M3 list-detail list pane width metric; recorded in `docs/style-notes.md`. */
val AlbumsListPaneWidth = 360.dp

/**
 * Two-pane Albums layout for expanded and wider windows: a fixed-width album list on the
 * start side and the selected album's detail grid on the end side, separated by a stock
 * [VerticalDivider]. The selection state ([selectedAlbumId], null initially) is hoisted to
 * the app shell (`rememberSaveable`) so it survives opening a photo and activity recreation.
 * Tapping a photo forwards the selected album id and the photo index within that album.
 * If the selected album disappears from the loaded photos, the selection auto-clears back
 * to the hint via [onSelectAlbum]; the effect is keyed on the `Ready` photo list, so an
 * empty `Ready` list still clears a stale selection.
 * The two-pane split is only shown when access is not denied and photos are `Ready` and
 * non-empty; otherwise the full-width single-pane [AlbumsListContent] renders the
 * permission, loading, error, or empty state once.
 */
@Composable
fun AlbumsTwoPane(
    access: MediaAccess,
    photosState: PhotosState,
    images: ImageLoader,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onPhotoClick: (albumId: String, index: Int) -> Unit,
    selectedAlbumId: String?,
    onSelectAlbum: (String?) -> Unit,
    gridSize: GridSize,
    onGridSizeChange: (GridSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    val readyPhotos = (photosState as? PhotosState.Ready)?.photos
    if (readyPhotos != null) {
        LaunchedEffect(readyPhotos, selectedAlbumId) {
            if (selectedAlbumId != null && readyPhotos.none { it.bucketId == selectedAlbumId }) {
                onSelectAlbum(null)
            }
        }
    }
    if (access == MediaAccess.DENIED || readyPhotos == null || readyPhotos.isEmpty()) {
        AlbumsListContent(
            access = access,
            photosState = photosState,
            images = images,
            onRequestAccess = onRequestAccess,
            onOpenSettings = onOpenSettings,
            onRetry = onRetry,
            onAlbumClick = { onSelectAlbum(it) },
            modifier = modifier.fillMaxSize(),
            selectedAlbumId = selectedAlbumId,
        )
        return
    }
    Row(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .width(AlbumsListPaneWidth)
                .fillMaxHeight(),
        ) {
            AlbumsListContent(
                access = access,
                photosState = photosState,
                images = images,
                onRequestAccess = onRequestAccess,
                onOpenSettings = onOpenSettings,
                onRetry = onRetry,
                onAlbumClick = { onSelectAlbum(it) },
                modifier = Modifier.fillMaxSize(),
                selectedAlbumId = selectedAlbumId,
            )
        }
        VerticalDivider()
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            val albumId = selectedAlbumId
            if (albumId == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.albums_select_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            } else {
                AlbumDetailContent(
                    albumId = albumId,
                    access = access,
                    photosState = photosState,
                    images = images,
                    onRequestAccess = onRequestAccess,
                    onOpenSettings = onOpenSettings,
                    onRetry = onRetry,
                    onPhotoClick = { index -> onPhotoClick(albumId, index) },
                    gridSize = gridSize,
                    onGridSizeChange = onGridSizeChange,
                    modifier = Modifier.fillMaxSize(),
                    showTitle = true,
                )
            }
        }
    }
}
