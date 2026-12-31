package com.materialapps.gallery.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.materialapps.gallery.R
import com.materialapps.gallery.data.Album
import com.materialapps.gallery.data.ImageLoader
import com.materialapps.gallery.data.MediaAccess
import com.materialapps.gallery.data.buildAlbums
import com.materialapps.gallery.ui.ExpandedContentMaxWidth
import com.materialapps.gallery.ui.PhotosState
import com.materialapps.gallery.ui.components.AsyncThumbnail
import com.materialapps.gallery.ui.components.EmptyState
import com.materialapps.gallery.ui.components.ErrorState
import com.materialapps.gallery.ui.components.LoadingState
import com.materialapps.gallery.ui.components.PermissionRequired

/**
 * Albums destination: dispatches on media access and [photosState] to the permission
 * prompt, loading/error/empty states, or the bucket list built from the loaded photos.
 * [onAlbumClick] receives the tapped album's bucket id.
 */
@Composable
fun AlbumsScreen(
    access: MediaAccess,
    photosState: PhotosState,
    images: ImageLoader,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onAlbumClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AlbumsListContent(
        access = access,
        photosState = photosState,
        images = images,
        onRequestAccess = onRequestAccess,
        onOpenSettings = onOpenSettings,
        onRetry = onRetry,
        onAlbumClick = onAlbumClick,
        modifier = modifier,
    )
}

/**
 * Albums list body shared by the single-pane [AlbumsScreen] and the two-pane
 * [AlbumsTwoPane] left pane. Sets the `selected` semantics property on every row and
 * highlights the matching row when [selectedAlbumId] is non-null (selection container
 * colors `secondaryContainer`/`onSecondaryContainer`).
 */
@Composable
internal fun AlbumsListContent(
    access: MediaAccess,
    photosState: PhotosState,
    images: ImageLoader,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onAlbumClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedAlbumId: String? = null,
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
                val unknownName = stringResource(R.string.album_unknown_name)
                val albums = remember(photosState.photos, unknownName) {
                    buildAlbums(photosState.photos, unknownName)
                }
                if (albums.isEmpty()) {
                    EmptyState(
                        iconRes = R.drawable.ic_photo_album,
                        titleRes = R.string.albums_empty_title,
                        bodyRes = R.string.albums_empty_body,
                        modifier = modifier,
                    )
                } else {
                    Box(
                        modifier = modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .widthIn(max = ExpandedContentMaxWidth)
                                .fillMaxWidth()
                                .fillMaxHeight(),
                        ) {
                            items(albums, key = { it.bucketId }) { album ->
                                AlbumRow(
                                    album = album,
                                    images = images,
                                    isSelected = album.bucketId == selectedAlbumId,
                                    onClick = { onAlbumClick(album.bucketId) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Single album entry: rounded cover thumbnail, album name, and localized photo count. */
@Composable
private fun AlbumRow(
    album: Album,
    images: ImageLoader,
    isSelected: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = if (isSelected) {
        ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            headlineColor = MaterialTheme.colorScheme.onSecondaryContainer,
            supportingColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    } else {
        ListItemDefaults.colors()
    }
    ListItem(
        headlineContent = {
            Text(
                text = album.name,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = pluralStringResource(
                    R.plurals.album_photo_count,
                    album.count,
                    album.count,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                AsyncThumbnail(
                    photo = album.cover,
                    images = images,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
        colors = colors,
        modifier = Modifier
            .semantics { selected = isSelected }
            .clickable(role = Role.Button, onClick = onClick),
    )
}
