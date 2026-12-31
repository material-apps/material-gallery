package com.materialapps.gallery.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.materialapps.gallery.R
import com.materialapps.gallery.data.ImageLoader
import com.materialapps.gallery.data.Photo
import com.materialapps.gallery.ui.viewer.ZoomMath
import com.materialapps.gallery.ui.viewer.ZoomState

/**
 * Accumulated pinch scale factor threshold before a multi-finger gesture starts consuming, and
 * the pan-distance threshold (via touch slop) before a pan while zoomed starts consuming.
 */
private const val ZoomGestureSlop = 0.02f

/** Internal load state for [ZoomablePhoto]. */
private sealed interface FullImageState {
    data object Loading : FullImageState
    data class Loaded(val bitmap: Bitmap) : FullImageState
    data object Failed : FullImageState
}

/**
 * Fitted ContentScale.Fit content size for the loaded bitmap in a view of [viewWidth] x
 * [viewHeight], falling back to the view size when no bitmap is loaded.
 */
private fun fittedContentSize(
    state: FullImageState,
    viewWidth: Float,
    viewHeight: Float,
): Pair<Float, Float> {
    val bitmap = (state as? FullImageState.Loaded)?.bitmap
        ?: return viewWidth to viewHeight
    val imageWidth = bitmap.width.toFloat()
    val imageHeight = bitmap.height.toFloat()
    return ZoomMath.fittedContentWidth(
        imageWidth,
        imageHeight,
        viewWidth,
        viewHeight,
    ) to ZoomMath.fittedContentHeight(
        imageWidth,
        imageHeight,
        viewWidth,
        viewHeight,
    )
}

/**
 * Full-size photo page with pinch/double-tap zoom and pan. Shows a loading indicator while
 * the full image decodes and a broken-image state when it cannot be loaded. Unzoomed
 * single-finger drags are left unconsumed so an enclosing pager can scroll; while zoomed
 * the gesture consumes pans. [onZoomedChange] reports zoom state transitions and
 * [onSingleTap] fires for single taps (after the double-tap timeout when double-tap zoom is
 * handled).
 */
@Composable
fun ZoomablePhoto(
    photo: Photo,
    images: ImageLoader,
    modifier: Modifier = Modifier,
    onZoomedChange: (Boolean) -> Unit = {},
    onSingleTap: () -> Unit = {},
) {
    val uri = remember(photo.uri) { Uri.parse(photo.uri) }
    var attempt by remember(photo.id) { mutableStateOf(0) }
    val state by produceState<FullImageState>(
        initialValue = FullImageState.Loading,
        key1 = photo.id,
        key2 = attempt,
    ) {
        value = FullImageState.Loading
        val bitmap = images.loadFullImage(uri)
        value = if (bitmap != null) FullImageState.Loaded(bitmap) else FullImageState.Failed
    }
    var zoom by remember(photo.id) { mutableStateOf(ZoomState()) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val loadingLabel = stringResource(R.string.viewer_loading)
    val currentOnZoomedChange by rememberUpdatedState(onZoomedChange)
    val currentOnSingleTap by rememberUpdatedState(onSingleTap)
    val isZoomed by remember(photo.id) { derivedStateOf { zoom.isZoomed } }
    LaunchedEffect(isZoomed) { currentOnZoomedChange(isZoomed) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .onSizeChanged { size ->
                viewSize = size
                val loaded = (state as? FullImageState.Loaded)?.bitmap
                if (size.width > 0 && size.height > 0 && loaded != null) {
                    val width = size.width.toFloat()
                    val height = size.height.toFloat()
                    val (fitW, fitH) = fittedContentSize(state, width, height)
                    zoom = ZoomMath.clampOffsets(zoom, width, height, fitW, fitH)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        when (val current = state) {
            is FullImageState.Loaded -> {
                val imageBitmap = remember(current.bitmap) { current.bitmap.asImageBitmap() }
                Image(
                    bitmap = imageBitmap,
                    contentDescription = stringResource(
                        R.string.photo_content_description,
                        photo.displayName,
                    ),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(photo.id) {
                            val touchSlop = viewConfiguration.touchSlop
                            var accumulatedPan = Offset.Zero
                            var accumulatedZoom = 1f
                            var transforming = false
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                accumulatedPan = Offset.Zero
                                accumulatedZoom = 1f
                                transforming = false
                                var active = true
                                while (active) {
                                    val event = awaitPointerEvent()
                                    active = event.changes.any { it.pressed }
                                    val pressed = event.changes.count { it.pressed }
                                    val multiTouch = pressed >= 2
                                    val zoomedNow = zoom.isZoomed
                                    if (!multiTouch && !zoomedNow) continue
                                    if (event.changes.any { it.isConsumed }) continue
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    val width = viewSize.width.toFloat()
                                    val height = viewSize.height.toFloat()
                                    if (!centroid.isSpecified || width <= 0f || height <= 0f) continue
                                    val (fitW, fitH) = fittedContentSize(state, width, height)
                                    if (!transforming) {
                                        accumulatedPan += panChange
                                        accumulatedZoom *= zoomChange
                                        val pastSlop =
                                            accumulatedPan.getDistance() > touchSlop ||
                                                kotlin.math.abs(accumulatedZoom - 1f) > ZoomGestureSlop
                                        if (!pastSlop) continue
                                        transforming = true
                                    }
                                    zoom = ZoomMath.settle(
                                        ZoomMath.applyTransform(
                                            zoom,
                                            zoomChange,
                                            panChange.x,
                                            panChange.y,
                                            centroid.x,
                                            centroid.y,
                                            width,
                                            height,
                                            fitW,
                                            fitH,
                                        ),
                                    )
                                    event.changes.forEach { change -> change.consume() }
                                }
                            }
                        }
                        .pointerInput(photo.id) {
                            detectTapGestures(
                                onTap = { currentOnSingleTap() },
                                onDoubleTap = { position ->
                                    if (viewSize.width > 0 && viewSize.height > 0) {
                                        val width = viewSize.width.toFloat()
                                        val height = viewSize.height.toFloat()
                                        val (fitW, fitH) = fittedContentSize(state, width, height)
                                        zoom = ZoomMath.applyDoubleTap(
                                            zoom,
                                            position.x,
                                            position.y,
                                            width,
                                            height,
                                            fitW,
                                            fitH,
                                        )
                                    }
                                },
                            )
                        }
                        .graphicsLayer {
                            scaleX = zoom.scale
                            scaleY = zoom.scale
                            translationX = zoom.offsetX
                            translationY = zoom.offsetY
                        },
                )
            }

            FullImageState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.semantics { contentDescription = loadingLabel },
                )
            }

            FullImageState.Failed -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_broken_image),
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.viewer_load_error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                TextButton(onClick = { attempt += 1 }) {
                    Text(text = stringResource(R.string.action_retry))
                }
            }
        }
    }
}
