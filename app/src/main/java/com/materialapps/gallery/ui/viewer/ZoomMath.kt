package com.materialapps.gallery.ui.viewer

import kotlin.math.max

const val MinZoom = 1f
const val MaxZoom = 5f
const val DoubleTapZoom = 2.5f
const val ZoomEpsilon = 0.001f

/** Current photo zoom: uniform [scale] plus translation ([offsetX], [offsetY]) in pixels. */
data class ZoomState(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
) {
    val isZoomed: Boolean
        get() = scale > 1f + ZoomEpsilon
}

/**
 * Pure zoom/pan math for the photo viewer.
 *
 * Coordinate convention: the view has size ([viewWidth], [viewHeight]) and the image is
 * drawn centered in it at rest. A point at image coordinates maps to screen coordinates as
 * `screen = center + (image - center) * scale + offset`, where `center` is the view center
 * and `offset` is in pixels. At scale 1 the offset is always zero.
 */
object ZoomMath {

    /** Clamps [scale] into [MinZoom, MaxZoom]; NaN maps to [MinZoom]. */
    fun clampScale(scale: Float): Float =
        if (scale.isNaN()) MinZoom else scale.coerceIn(MinZoom, MaxZoom)

    /**
     * Largest allowed horizontal offset magnitude at [scale] for a [contentWidth]-wide
     * ContentScale.Fit content rectangle centered in a [viewWidth]-wide view. Defaults to
     * using the view width for both so callers without content bounds keep working.
     */
    fun maxOffsetX(
        scale: Float,
        viewWidth: Float,
        contentWidth: Float = viewWidth,
    ): Float {
        val scaledContent = clampScale(scale) * contentWidth.coerceAtLeast(0f)
        return ((scaledContent - viewWidth.coerceAtLeast(0f)) / 2f).coerceAtLeast(0f)
    }

    /**
     * Largest allowed vertical offset magnitude at [scale] for a [contentHeight]-tall
     * ContentScale.Fit content rectangle centered in a [viewHeight]-tall view. Defaults to
     * using the view height for both so callers without content bounds keep working.
     */
    fun maxOffsetY(
        scale: Float,
        viewHeight: Float,
        contentHeight: Float = viewHeight,
    ): Float {
        val scaledContent = clampScale(scale) * contentHeight.coerceAtLeast(0f)
        return ((scaledContent - viewHeight.coerceAtLeast(0f)) / 2f).coerceAtLeast(0f)
    }

    /**
     * Clamps scale and offsets to the view and content bounds. Non-finite (NaN) offsets become
     * 0, and offsets become 0 when either view dimension is non-positive.
     */
    fun clampOffsets(
        state: ZoomState,
        viewWidth: Float,
        viewHeight: Float,
        contentWidth: Float = viewWidth,
        contentHeight: Float = viewHeight,
    ): ZoomState {
        val scale = clampScale(state.scale)
        if (!(viewWidth > 0f) || !(viewHeight > 0f)) return ZoomState(scale, 0f, 0f)
        val maxX = maxOffsetX(scale, viewWidth, contentWidth)
        val maxY = maxOffsetY(scale, viewHeight, contentHeight)
        val x = sanitizeOffset(state.offsetX).coerceIn(-maxX, maxX)
        val y = sanitizeOffset(state.offsetY).coerceIn(-maxY, maxY)
        return ZoomState(scale, x, y)
    }

    /**
     * Applies a pinch zoom of factor [zoomChange] around the centroid ([centroidX],
     * [centroidY]) together with a pan of ([panX], [panY]) pixels, keeping the point under
     * the centroid fixed on screen. Content dimensions bound the pan; they default to the
     * view size.
     */
    fun applyTransform(
        state: ZoomState,
        zoomChange: Float,
        panX: Float,
        panY: Float,
        centroidX: Float,
        centroidY: Float,
        viewWidth: Float,
        viewHeight: Float,
        contentWidth: Float = viewWidth,
        contentHeight: Float = viewHeight,
    ): ZoomState {
        val safeZoom = if (!zoomChange.isFinite() || zoomChange <= 0f) 1f else zoomChange
        val safePanX = if (panX.isNaN()) 0f else panX
        val safePanY = if (panY.isNaN()) 0f else panY
        val centerX = viewWidth / 2f
        val centerY = viewHeight / 2f
        val safeCentroidX = if (centroidX.isFinite()) centroidX else centerX
        val safeCentroidY = if (centroidY.isFinite()) centroidY else centerY

        val oldScale = clampScale(state.scale)
        val newScale = clampScale(oldScale * safeZoom)
        val ratio = newScale / oldScale
        val cx = safeCentroidX - centerX
        val cy = safeCentroidY - centerY
        val rawX = state.offsetX * ratio + cx * (1f - ratio) + safePanX
        val rawY = state.offsetY * ratio + cy * (1f - ratio) + safePanY
        return clampOffsets(
            ZoomState(newScale, rawX, rawY),
            viewWidth,
            viewHeight,
            contentWidth,
            contentHeight,
        )
    }

    /**
     * Double tap: resets to identity when already zoomed, otherwise zooms to [DoubleTapZoom]
     * keeping the tapped point fixed on screen. Content dimensions bound the offsets; they
     * default to the view size.
     */
    fun applyDoubleTap(
        state: ZoomState,
        tapX: Float,
        tapY: Float,
        viewWidth: Float,
        viewHeight: Float,
        contentWidth: Float = viewWidth,
        contentHeight: Float = viewHeight,
    ): ZoomState {
        val clamped = clampOffsets(state, viewWidth, viewHeight, contentWidth, contentHeight)
        if (clamped.isZoomed) return ZoomState()
        val safeTapX = if (tapX.isFinite()) tapX else viewWidth / 2f
        val safeTapY = if (tapY.isFinite()) tapY else viewHeight / 2f
        val cx = safeTapX - viewWidth / 2f
        val cy = safeTapY - viewHeight / 2f
        val ox = cx * (1f - DoubleTapZoom)
        val oy = cy * (1f - DoubleTapZoom)
        return clampOffsets(
            ZoomState(DoubleTapZoom, ox, oy),
            viewWidth,
            viewHeight,
            contentWidth,
            contentHeight,
        )
    }

    /**
     * Width of the ContentScale.Fit content rectangle at scale 1 for an image of
     * [imageWidth] x [imageHeight] pixels centered in a [viewWidth] x [viewHeight] view.
     * Returns the non-negative view width when any input is non-positive.
     */
    fun fittedContentWidth(
        imageWidth: Float,
        imageHeight: Float,
        viewWidth: Float,
        viewHeight: Float,
    ): Float {
        if (imageWidth <= 0f || imageHeight <= 0f || viewWidth <= 0f || viewHeight <= 0f) {
            return max(0f, viewWidth)
        }
        val fit = minOf(viewWidth / imageWidth, viewHeight / imageHeight)
        return imageWidth * fit
    }

    /**
     * Height of the ContentScale.Fit content rectangle at scale 1 for an image of
     * [imageWidth] x [imageHeight] pixels centered in a [viewWidth] x [viewHeight] view.
     * Returns the non-negative view height when any input is non-positive.
     */
    fun fittedContentHeight(
        imageWidth: Float,
        imageHeight: Float,
        viewWidth: Float,
        viewHeight: Float,
    ): Float {
        if (imageWidth <= 0f || imageHeight <= 0f || viewWidth <= 0f || viewHeight <= 0f) {
            return max(0f, viewHeight)
        }
        val fit = minOf(viewWidth / imageWidth, viewHeight / imageHeight)
        return imageHeight * fit
    }

    /**
     * Finalizes a gesture: snaps scales at or below [MinZoom] + [ZoomEpsilon] back to
     * identity and otherwise keeps the clamped scale and offsets (NaN offsets become 0).
     * Callers with view bounds should run [clampOffsets] as needed.
     */
    fun settle(state: ZoomState): ZoomState {
        val scale = clampScale(state.scale)
        if (scale <= MinZoom + ZoomEpsilon) return ZoomState()
        return ZoomState(scale, sanitizeOffset(state.offsetX), sanitizeOffset(state.offsetY))
    }

    private fun sanitizeOffset(value: Float): Float = if (value.isNaN()) 0f else value
}
