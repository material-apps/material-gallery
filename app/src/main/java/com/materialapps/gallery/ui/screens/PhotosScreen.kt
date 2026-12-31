package com.materialapps.gallery.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.materialapps.gallery.R
import com.materialapps.gallery.data.GridSize
import com.materialapps.gallery.data.ImageLoader
import com.materialapps.gallery.data.MediaAccess
import com.materialapps.gallery.data.Photo
import com.materialapps.gallery.data.buildTimeline
import com.materialapps.gallery.ui.LargeFontScaleThreshold
import com.materialapps.gallery.ui.PhotosState
import com.materialapps.gallery.ui.components.EmptyState
import com.materialapps.gallery.ui.components.ErrorState
import com.materialapps.gallery.ui.components.GalleryGridSpacing
import com.materialapps.gallery.ui.components.LoadingState
import com.materialapps.gallery.ui.components.PermissionRequired
import com.materialapps.gallery.ui.components.PhotoTile
import com.materialapps.gallery.ui.components.gridMinCellFor
import com.materialapps.gallery.ui.components.gridPinchToResize
import java.text.SimpleDateFormat
import java.time.ZoneId
import java.util.Calendar
import java.util.TimeZone

/**
 * Photos timeline: dispatches on media access and [photosState] to the permission prompt,
 * loading/error/empty states, or the month-sectioned photo grid. [onPhotoClick] receives the
 * index of the tapped photo in the full photo list.
 */
@Composable
fun PhotosScreen(
    photosState: PhotosState,
    access: MediaAccess,
    images: ImageLoader,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onManageAccess: () -> Unit,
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

            is PhotosState.Ready -> if (photosState.photos.isEmpty()) {
                if (access == MediaAccess.PARTIAL) {
                    Column(modifier = modifier.fillMaxSize()) {
                        PartialAccessBanner(onManageAccess = onManageAccess)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            EmptyState(
                                iconRes = R.drawable.ic_photo_library,
                                titleRes = R.string.photos_empty_title,
                                bodyRes = R.string.photos_empty_body,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                } else {
                    EmptyState(
                        iconRes = R.drawable.ic_photo_library,
                        titleRes = R.string.photos_empty_title,
                        bodyRes = R.string.photos_empty_body,
                        modifier = modifier,
                    )
                }
            } else {
                TimelineGrid(
                    photos = photosState.photos,
                    access = access,
                    images = images,
                    onManageAccess = onManageAccess,
                    onPhotoClick = onPhotoClick,
                    gridSize = gridSize,
                    onGridSizeChange = onGridSizeChange,
                    modifier = modifier,
                )
            }
        }
    }
}

@Composable
private fun TimelineGrid(
    photos: List<Photo>,
    access: MediaAccess,
    images: ImageLoader,
    onManageAccess: () -> Unit,
    onPhotoClick: (Int) -> Unit,
    gridSize: GridSize,
    onGridSizeChange: (GridSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = ZoneId.systemDefault()
    val sections = remember(photos, zone) { buildTimeline(photos, zone) }
    val indexById = remember(photos) {
        photos.withIndex().associate { (index, photo) -> photo.id to index }
    }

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
        if (access == MediaAccess.PARTIAL) {
            item(
                key = "partial-banner",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                PartialAccessBanner(onManageAccess = onManageAccess)
            }
        }

        sections.forEach { section ->
            item(
                key = "month-${section.year}-${section.month}",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                MonthHeader(year = section.year, month = section.month)
            }
            items(
                items = section.photos,
                key = { it.id },
            ) { photo ->
                PhotoTile(
                    photo = photo,
                    images = images,
                    onClick = { indexById[photo.id]?.let(onPhotoClick) },
                )
            }
        }
    }
}

/** Localized month-year heading; undated sections (`year == 0`, `month == 0`) show a fallback. */
@Composable
private fun MonthHeader(
    year: Int,
    month: Int,
) {
    val locale = LocalConfiguration.current.locales[0]
    val zone = ZoneId.systemDefault()
    val label = remember(year, month, locale, zone) {
        if (year == 0 || month == 0) {
            null
        } else {
            val pattern = DateFormat.getBestDateTimePattern(locale, "yMMMM")
            SimpleDateFormat(pattern, locale).format(
                Calendar.getInstance(TimeZone.getTimeZone(zone)).apply {
                    clear()
                    set(year, month - 1, 1)
                }.time,
            )
        }
    }
    Text(
        text = label ?: stringResource(R.string.month_unknown),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

/** Banner shown above the grid while only user-selected photos are visible (partial access). */
@Composable
private fun PartialAccessBanner(
    onManageAccess: () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        if (fontScale >= LargeFontScaleThreshold) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.permission_partial_banner),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    TextButton(onClick = onManageAccess) {
                        Text(text = stringResource(R.string.permission_manage))
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.permission_partial_banner),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onManageAccess) {
                    Text(text = stringResource(R.string.permission_manage))
                }
            }
        }
    }
}
