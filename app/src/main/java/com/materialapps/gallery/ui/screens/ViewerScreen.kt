package com.materialapps.gallery.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.materialapps.gallery.R
import com.materialapps.gallery.data.ImageLoader
import com.materialapps.gallery.data.Photo
import com.materialapps.gallery.ui.LargeFontScaleThreshold
import com.materialapps.gallery.ui.PhotosState
import com.materialapps.gallery.ui.components.ErrorState
import com.materialapps.gallery.ui.components.LoadingState
import com.materialapps.gallery.ui.components.ZoomablePhoto
import java.text.DateFormat as JavaDateFormat
import java.util.Date

/**
 * Full-screen photo viewer: a [HorizontalPager] of zoomable photos with a top app bar for
 * back, favorite, details, and share actions. Pager scrolling is disabled while the current
 * photo is zoomed so panning a zoomed photo does not change pages.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(
    photos: List<Photo>,
    startIndex: Int,
    images: ImageLoader,
    favoriteIds: Set<Long>,
    onToggleFavorite: (Long) -> Unit,
    onBack: () -> Unit,
    photosState: PhotosState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var zoomed by remember { mutableStateOf(false) }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    var chromeVisible by rememberSaveable { mutableStateOf(true) }

    if (photos.isEmpty()) {
        Scaffold(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                TopAppBar(
                    title = {},
                    navigationIcon = { BackIconButton(onBack) },
                )
            },
        ) { inner ->
            Box(
                modifier = Modifier
                    .padding(inner)
                    .fillMaxSize(),
            ) {
                when (photosState) {
                    PhotosState.Idle,
                    PhotosState.Loading -> LoadingState(modifier = Modifier.fillMaxSize())

                    PhotosState.Error -> ErrorState(
                        titleRes = R.string.photos_load_error_title,
                        bodyRes = R.string.photos_load_error_body,
                        onRetry = onRetry,
                        modifier = Modifier.fillMaxSize(),
                    )

                    is PhotosState.Ready -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.viewer_unavailable),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }
            }
        }
        return
    }

    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, photos.lastIndex),
        pageCount = { photos.size },
    )
    val currentPhoto = photos.getOrNull(pagerState.currentPage)
    LaunchedEffect(currentPhoto?.id) {
        zoomed = false
        chromeVisible = true
    }

    val locale = LocalConfiguration.current.locales[0]
    val titleLabel = if (currentPhoto == null || currentPhoto.dateMillis <= 0L) {
        stringResource(R.string.viewer_date_unknown)
    } else {
        remember(currentPhoto.id, locale) {
            JavaDateFormat.getDateInstance(JavaDateFormat.MEDIUM, locale)
                .format(Date(currentPhoto.dateMillis))
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            if (chromeVisible) {
                TopAppBar(
                    title = {
                        Text(
                            text = titleLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = { BackIconButton(onBack) },
                    actions = {
                        if (currentPhoto != null) {
                            val isFavorite = currentPhoto.id in favoriteIds
                            IconButton(onClick = { onToggleFavorite(currentPhoto.id) }) {
                                Icon(
                                    painter = painterResource(
                                        if (isFavorite) {
                                            R.drawable.ic_favorite_filled
                                        } else {
                                            R.drawable.ic_favorite
                                        },
                                    ),
                                    contentDescription = stringResource(
                                        if (isFavorite) {
                                            R.string.viewer_action_unfavorite
                                        } else {
                                            R.string.viewer_action_favorite
                                        },
                                    ),
                                )
                            }
                            IconButton(onClick = { showInfo = true }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_info),
                                    contentDescription = stringResource(R.string.viewer_action_info),
                                )
                            }
                            IconButton(onClick = { sharePhoto(context, currentPhoto) }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_share),
                                    contentDescription = stringResource(R.string.viewer_action_share),
                                )
                            }
                        }
                    },
                )
            }
        },
    ) { inner ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .padding(inner)
                .fillMaxSize(),
            userScrollEnabled = !zoomed,
            beyondViewportPageCount = 1,
            key = { index -> photos[index].id },
        ) { page ->
            ZoomablePhoto(
                photo = photos[page],
                images = images,
                modifier = Modifier.fillMaxSize(),
                onZoomedChange = { zoomed = it },
                onSingleTap = { chromeVisible = !chromeVisible },
            )
        }
    }

    if (showInfo && currentPhoto != null) {
        PhotoInfoSheet(photo = currentPhoto, onDismiss = { showInfo = false })
    }
}

@Composable
private fun BackIconButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(
            painter = painterResource(R.drawable.ic_arrow_back),
            contentDescription = stringResource(R.string.nav_back),
        )
    }
}

private fun sharePhoto(context: Context, photo: Photo) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = photo.mimeType.ifBlank { "image/*" }
        putExtra(Intent.EXTRA_STREAM, Uri.parse(photo.uri))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(
        send,
        context.getString(R.string.viewer_share_chooser),
    ).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(chooser) }
}

private fun openWith(context: Context, photo: Photo) {
    val view = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(photo.uri), photo.mimeType.ifBlank { "image/*" })
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(
        view,
        context.getString(R.string.viewer_open_with),
    ).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(chooser) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoInfoSheet(
    photo: Photo,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        val context = LocalContext.current
        val locale = LocalConfiguration.current.locales[0]
        val dateTimeLabel = if (photo.dateMillis <= 0L) {
            stringResource(R.string.viewer_date_unknown)
        } else {
            remember(photo.id, locale) {
                JavaDateFormat.getDateTimeInstance(
                    JavaDateFormat.MEDIUM,
                    JavaDateFormat.SHORT,
                    locale,
                ).format(Date(photo.dateMillis))
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            Text(
                text = photo.displayName.ifBlank {
                    stringResource(R.string.viewer_info_title)
                },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(16.dp))
            InfoRow(
                label = stringResource(R.string.viewer_info_album),
                value = photo.bucketName.ifBlank {
                    stringResource(R.string.album_unknown_name)
                },
            )
            InfoRow(
                label = stringResource(R.string.viewer_info_date),
                value = dateTimeLabel,
            )
            InfoRow(
                label = stringResource(R.string.viewer_info_dimensions),
                value = stringResource(
                    R.string.viewer_dimensions_value,
                    photo.widthPx,
                    photo.heightPx,
                ),
            )
            InfoRow(
                label = stringResource(R.string.viewer_info_size),
                value = Formatter.formatShortFileSize(context, photo.sizeBytes),
            )
            InfoRow(
                label = stringResource(R.string.viewer_info_type),
                value = photo.mimeType.ifBlank { "-" },
            )
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = {
                    openWith(context, photo)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.viewer_open_with))
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    val fontScale = LocalDensity.current.fontScale
    if (fontScale >= LargeFontScaleThreshold) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(16.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.4f),
            )
        }
    }
}
