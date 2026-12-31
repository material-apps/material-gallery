package com.materialapps.gallery.ui.viewer

import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomMathTest {

    private val delta = 0.01f

    private fun assertState(
        expected: ZoomState,
        actual: ZoomState,
        message: String = "",
    ) {
        assertEquals("$message scale", expected.scale, actual.scale, delta)
        assertEquals("$message offsetX", expected.offsetX, actual.offsetX, delta)
        assertEquals("$message offsetY", expected.offsetY, actual.offsetY, delta)
    }

    @Test
    fun clampScaleBoundsAndSpecialValues() {
        assertEquals(MinZoom, ZoomMath.clampScale(0.5f), delta)
        assertEquals(MinZoom, ZoomMath.clampScale(-3f), delta)
        assertEquals(MinZoom, ZoomMath.clampScale(MinZoom), delta)
        assertEquals(2.5f, ZoomMath.clampScale(2.5f), delta)
        assertEquals(MaxZoom, ZoomMath.clampScale(MaxZoom), delta)
        assertEquals(MaxZoom, ZoomMath.clampScale(6f), delta)
        assertEquals(MinZoom, ZoomMath.clampScale(Float.NaN), delta)
        assertEquals(MaxZoom, ZoomMath.clampScale(Float.POSITIVE_INFINITY), delta)
        assertEquals(MinZoom, ZoomMath.clampScale(Float.NEGATIVE_INFINITY), delta)
    }

    @Test
    fun maxOffsetUsesClampedScaleAndNonNegativeViewSize() {
        assertEquals(0f, ZoomMath.maxOffsetX(1f, 1000f), delta)
        assertEquals(500f, ZoomMath.maxOffsetX(2f, 1000f), delta)
        assertEquals(0f, ZoomMath.maxOffsetX(2f, 0f), delta)
        assertEquals(0f, ZoomMath.maxOffsetX(2f, -100f), delta)
        assertEquals(2000f, ZoomMath.maxOffsetX(6f, 1000f), delta)
        assertEquals(0f, ZoomMath.maxOffsetX(Float.NaN, 1000f), delta)
        assertEquals(0f, ZoomMath.maxOffsetY(1f, 800f), delta)
        assertEquals(400f, ZoomMath.maxOffsetY(2f, 800f), delta)
        assertEquals(1600f, ZoomMath.maxOffsetY(5f, 800f), delta)
        assertEquals(0f, ZoomMath.maxOffsetY(2f, -10f), delta)
    }

    @Test
    fun identityStateAtScaleOne() {
        val identity = ZoomState()
        assertEquals(1f, identity.scale, delta)
        assertEquals(0f, identity.offsetX, delta)
        assertEquals(0f, identity.offsetY, delta)
        assertFalse(identity.isZoomed)
        assertFalse(ZoomState(scale = 1.0005f).isZoomed)
        assertTrue(ZoomState(scale = 1.01f).isZoomed)
        assertState(identity, ZoomMath.clampOffsets(identity, 1000f, 800f))
    }

    @Test
    fun singleFingerPanAtScaleOneStaysIdentity() {
        val result = ZoomMath.applyTransform(
            state = ZoomState(),
            zoomChange = 1f,
            panX = 120f,
            panY = -80f,
            centroidX = 500f,
            centroidY = 400f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        assertState(ZoomState(), result)
        assertFalse(result.isZoomed)

        val hugePan = ZoomMath.applyTransform(
            state = ZoomState(),
            zoomChange = 1f,
            panX = 5000f,
            panY = 5000f,
            centroidX = 0f,
            centroidY = 0f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        assertState(ZoomState(), hugePan)
    }

    @Test
    fun zoomTwoTimesAroundViewCenterKeepsZeroOffset() {
        val result = ZoomMath.applyTransform(
            state = ZoomState(),
            zoomChange = 2f,
            panX = 0f,
            panY = 0f,
            centroidX = 500f,
            centroidY = 400f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        assertState(ZoomState(scale = 2f), result)
        assertTrue(result.isZoomed)
    }

    @Test
    fun zoomAroundOffCenterPointAnchorsTapPoint() {
        val result = ZoomMath.applyTransform(
            state = ZoomState(),
            zoomChange = 2f,
            panX = 0f,
            panY = 0f,
            centroidX = 600f,
            centroidY = 400f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        assertState(ZoomState(scale = 2f, offsetX = -100f, offsetY = 0f), result)

        val vertical = ZoomMath.applyTransform(
            state = ZoomState(),
            zoomChange = 2f,
            panX = 0f,
            panY = 0f,
            centroidX = 500f,
            centroidY = 480f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        assertState(ZoomState(scale = 2f, offsetX = 0f, offsetY = -80f), vertical)
    }

    @Test
    fun zoomOutBackToOneResetsOffsets() {
        val result = ZoomMath.applyTransform(
            state = ZoomState(scale = 2f, offsetX = -300f, offsetY = 200f),
            zoomChange = 0.5f,
            panX = 0f,
            panY = 0f,
            centroidX = 500f,
            centroidY = 400f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        assertState(ZoomState(), result)
    }

    @Test
    fun panAtTwoTimesClampsToMaxOffset() {
        val far = ZoomMath.applyTransform(
            state = ZoomState(scale = 2f),
            zoomChange = 1f,
            panX = 5000f,
            panY = -5000f,
            centroidX = 500f,
            centroidY = 400f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        assertState(ZoomState(scale = 2f, offsetX = 500f, offsetY = -400f), far)

        val within = ZoomMath.applyTransform(
            state = ZoomState(scale = 2f),
            zoomChange = 1f,
            panX = 100f,
            panY = -50f,
            centroidX = 500f,
            centroidY = 400f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        assertState(ZoomState(scale = 2f, offsetX = 100f, offsetY = -50f), within)
    }

    @Test
    fun doubleTapFromIdentityZoomsToDoubleTapZoomAroundTap() {
        val result = ZoomMath.applyDoubleTap(
            state = ZoomState(),
            tapX = 700f,
            tapY = 200f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        // cx = 200, cy = -200, factor = 1 - 2.5 = -1.5 -> ox = -300, oy = 300.
        assertState(ZoomState(scale = 2.5f, offsetX = -300f, offsetY = 300f), result)

        val corner = ZoomMath.applyDoubleTap(
            state = ZoomState(),
            tapX = 1000f,
            tapY = 0f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        assertState(ZoomState(scale = 2.5f, offsetX = -750f, offsetY = 600f), corner)

        val outside = ZoomMath.applyDoubleTap(
            state = ZoomState(),
            tapX = 1200f,
            tapY = 400f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        // cx = 700 -> ox = -1050, clamped to -750.
        assertState(ZoomState(scale = 2.5f, offsetX = -750f, offsetY = 0f), outside)
    }

    @Test
    fun doubleTapWhileZoomedResetsToIdentity() {
        val zoomed = ZoomState(scale = 2.5f, offsetX = -300f, offsetY = 300f)
        assertState(
            ZoomState(),
            ZoomMath.applyDoubleTap(zoomed, 200f, 100f, 1000f, 800f),
        )
        val slightlyZoomed = ZoomState(scale = 1.5f, offsetX = 50f, offsetY = 25f)
        assertState(
            ZoomState(),
            ZoomMath.applyDoubleTap(slightlyZoomed, 500f, 400f, 1000f, 800f),
        )
    }

    @Test
    fun settleSnapsNearIdentityAndKeepsZoom() {
        assertState(ZoomState(), ZoomMath.settle(ZoomState(scale = 1.0005f, offsetX = 10f, offsetY = 20f)))
        assertState(ZoomState(), ZoomMath.settle(ZoomState(scale = 0.5f, offsetX = 10f, offsetY = 20f)))
        assertState(ZoomState(), ZoomMath.settle(ZoomState(scale = Float.NaN)))
        assertState(
            ZoomState(scale = 2f, offsetX = 30f, offsetY = -40f),
            ZoomMath.settle(ZoomState(scale = 2f, offsetX = 30f, offsetY = -40f)),
        )
        assertState(
            ZoomState(scale = 2f, offsetX = 0f, offsetY = 0f),
            ZoomMath.settle(ZoomState(scale = 2f, offsetX = Float.NaN, offsetY = Float.NaN)),
        )
        assertState(
            ZoomState(scale = MaxZoom, offsetX = 0f, offsetY = 0f),
            ZoomMath.settle(ZoomState(scale = 9f)),
        )
    }

    @Test
    fun invalidZoomChangeIsTreatedAsIdentity() {
        val base = ZoomState(scale = 2f, offsetX = 100f, offsetY = -50f)
        for (zoom in listOf(Float.NaN, 0f, -2f, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            val result = ZoomMath.applyTransform(
                state = base,
                zoomChange = zoom,
                panX = 20f,
                panY = 10f,
                centroidX = 500f,
                centroidY = 400f,
                viewWidth = 1000f,
                viewHeight = 800f,
            )
            assertState(ZoomState(scale = 2f, offsetX = 120f, offsetY = -40f), result, "zoom=$zoom")
        }
        val nanPan = ZoomMath.applyTransform(
            state = base,
            zoomChange = 1f,
            panX = Float.NaN,
            panY = Float.NaN,
            centroidX = Float.NaN,
            centroidY = Float.NaN,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        assertState(base, nanPan)
    }

    @Test
    fun clampOffsetsHandlesNaNAndNonPositiveView() {
        assertState(
            ZoomState(scale = 1.0005f, offsetX = 0f, offsetY = 0f),
            ZoomMath.clampOffsets(ZoomState(scale = 1.0005f), 1000f, 800f),
        )
        assertState(
            ZoomState(scale = 2f, offsetX = 0f, offsetY = 0f),
            ZoomMath.clampOffsets(
                ZoomState(scale = 2f, offsetX = Float.NaN, offsetY = Float.NaN),
                1000f,
                800f,
            ),
        )
        assertState(
            ZoomState(scale = 2f, offsetX = 500f, offsetY = -400f),
            ZoomMath.clampOffsets(ZoomState(scale = 2f, offsetX = 5000f, offsetY = -5000f), 1000f, 800f),
        )
        assertState(
            ZoomState(scale = MaxZoom, offsetX = 2000f, offsetY = -1600f),
            ZoomMath.clampOffsets(ZoomState(scale = 9f, offsetX = 5000f, offsetY = -5000f), 1000f, 800f),
        )
        assertState(
            ZoomState(scale = 2f, offsetX = 0f, offsetY = 0f),
            ZoomMath.clampOffsets(ZoomState(scale = 2f, offsetX = 100f, offsetY = 100f), 0f, 800f),
        )
        assertState(
            ZoomState(scale = 2f, offsetX = 0f, offsetY = 0f),
            ZoomMath.clampOffsets(ZoomState(scale = 2f, offsetX = 100f, offsetY = 100f), 1000f, -5f),
        )
        assertState(
            ZoomState(scale = 1f, offsetX = 0f, offsetY = 0f),
            ZoomMath.clampOffsets(ZoomState(scale = 0.2f, offsetX = 100f, offsetY = 100f), 1000f, 800f),
        )
    }

    @Test
    fun fittedContentSizeUsesContentScaleFit() {
        // Portrait 100x200 in a 1000x500 view -> 250x500.
        assertEquals(250f, ZoomMath.fittedContentWidth(100f, 200f, 1000f, 500f), delta)
        assertEquals(500f, ZoomMath.fittedContentHeight(100f, 200f, 1000f, 500f), delta)
        // Landscape 200x100 in a 1000x500 view -> 1000x500.
        assertEquals(1000f, ZoomMath.fittedContentWidth(200f, 100f, 1000f, 500f), delta)
        assertEquals(500f, ZoomMath.fittedContentHeight(200f, 100f, 1000f, 500f), delta)
        // Square 100x100 in a 1000x500 view -> 500x500.
        assertEquals(500f, ZoomMath.fittedContentWidth(100f, 100f, 1000f, 500f), delta)
        assertEquals(500f, ZoomMath.fittedContentHeight(100f, 100f, 1000f, 500f), delta)
        // Non-positive inputs fall back to the non-negative view dimension.
        assertEquals(1000f, ZoomMath.fittedContentWidth(0f, 200f, 1000f, 500f), delta)
        assertEquals(500f, ZoomMath.fittedContentHeight(0f, 200f, 1000f, 500f), delta)
        assertEquals(1000f, ZoomMath.fittedContentWidth(100f, -200f, 1000f, 500f), delta)
        assertEquals(1000f, ZoomMath.fittedContentWidth(100f, 200f, 1000f, 0f), delta)
        assertEquals(500f, ZoomMath.fittedContentHeight(100f, 200f, -1000f, 500f), delta)
        assertEquals(0f, ZoomMath.fittedContentHeight(100f, 200f, 1000f, -5f), delta)
        assertEquals(0f, ZoomMath.fittedContentWidth(100f, 200f, -1000f, 500f), delta)
    }

    @Test
    fun maxOffsetWithContentSmallerThanView() {
        // Portrait content 250x500 in a 1000x500 view.
        assertEquals(0f, ZoomMath.maxOffsetX(1f, 1000f, 250f), delta)
        assertEquals(0f, ZoomMath.maxOffsetY(1f, 500f, 500f), delta)
        assertEquals(0f, ZoomMath.maxOffsetX(2f, 1000f, 250f), delta)
        assertEquals(250f, ZoomMath.maxOffsetY(2f, 500f, 500f), delta)
        // Content matching the view keeps the original formula.
        assertEquals(500f, ZoomMath.maxOffsetX(2f, 1000f, 1000f), delta)
        assertEquals(0f, ZoomMath.maxOffsetX(2f, 1000f, 500f), delta)
    }

    @Test
    fun clampOffsetsRespectsContentBounds() {
        // Portrait content 250x500 at 2x in a 1000x500 view: no horizontal pan, 250 vertical.
        assertState(
            ZoomState(scale = 2f, offsetX = 0f, offsetY = -250f),
            ZoomMath.clampOffsets(
                ZoomState(scale = 2f, offsetX = 300f, offsetY = -900f),
                viewWidth = 1000f,
                viewHeight = 500f,
                contentWidth = 250f,
                contentHeight = 500f,
            ),
        )
        // At scale 1 all offsets collapse to zero even for content narrower than the view.
        assertState(
            ZoomState(scale = 1f, offsetX = 0f, offsetY = 0f),
            ZoomMath.clampOffsets(
                ZoomState(scale = 1f, offsetX = 100f, offsetY = 100f),
                viewWidth = 1000f,
                viewHeight = 500f,
                contentWidth = 250f,
                contentHeight = 500f,
            ),
        )
    }

    @Test
    fun applyTransformClampsPanToContentBounds() {
        // Portrait content 250x500 at 2x in a 1000x500 view: no horizontal slack, 250 vertical.
        val horizontalPan = ZoomMath.applyTransform(
            state = ZoomState(scale = 2f),
            zoomChange = 1f,
            panX = 1000f,
            panY = 0f,
            centroidX = 500f,
            centroidY = 250f,
            viewWidth = 1000f,
            viewHeight = 500f,
            contentWidth = 250f,
            contentHeight = 500f,
        )
        assertState(ZoomState(scale = 2f, offsetX = 0f, offsetY = 0f), horizontalPan)

        val verticalPan = ZoomMath.applyTransform(
            state = ZoomState(scale = 2f),
            zoomChange = 1f,
            panX = 0f,
            panY = 1000f,
            centroidX = 500f,
            centroidY = 250f,
            viewWidth = 1000f,
            viewHeight = 500f,
            contentWidth = 250f,
            contentHeight = 500f,
        )
        assertState(ZoomState(scale = 2f, offsetX = 0f, offsetY = 250f), verticalPan)
    }

    @Test
    fun randomizedOperationSequenceKeepsScaleAndOffsetsBounded() {
        val random = Random(42)
        val viewSizes = listOf(1000f to 800f, 400f to 300f, 1920f to 1080f)
        val zoomChanges = listOf(0.5f, 0.8f, 1f, 1.25f, 2f, 5f, Float.NaN, -1f, 0f)
        var state = ZoomState()
        var sawZoomed = false
        var sawIdentityAfterZoom = false

        repeat(500) { step ->
            val (viewWidth, viewHeight) = viewSizes[random.nextInt(viewSizes.size)]
            state = when (random.nextInt(4)) {
                0 -> ZoomMath.applyTransform(
                    state = state,
                    zoomChange = zoomChanges[random.nextInt(zoomChanges.size)],
                    panX = random.nextFloat() * 2000f - 1000f,
                    panY = random.nextFloat() * 2000f - 1000f,
                    centroidX = random.nextFloat() * (viewWidth + 200f) - 100f,
                    centroidY = random.nextFloat() * (viewHeight + 200f) - 100f,
                    viewWidth = viewWidth,
                    viewHeight = viewHeight,
                )
                1 -> ZoomMath.applyDoubleTap(
                    state = state,
                    tapX = random.nextFloat() * viewWidth,
                    tapY = random.nextFloat() * viewHeight,
                    viewWidth = viewWidth,
                    viewHeight = viewHeight,
                )
                2 -> ZoomMath.clampOffsets(ZoomMath.settle(state), viewWidth, viewHeight)
                else -> ZoomMath.clampOffsets(state, viewWidth, viewHeight)
            }

            assertFalse("step $step scale NaN", state.scale.isNaN())
            assertTrue("step $step scale ${state.scale}", state.scale in MinZoom..MaxZoom)
            assertFalse("step $step offsetX NaN", state.offsetX.isNaN())
            assertFalse("step $step offsetY NaN", state.offsetY.isNaN())

            val maxX = (state.scale - 1f) * viewWidth / 2f
            val maxY = (state.scale - 1f) * viewHeight / 2f
            assertTrue(
                "step $step |offsetX|=${abs(state.offsetX)} > $maxX",
                abs(state.offsetX) <= maxX + delta,
            )
            assertTrue(
                "step $step |offsetY|=${abs(state.offsetY)} > $maxY",
                abs(state.offsetY) <= maxY + delta,
            )
            if (state.isZoomed) {
                sawZoomed = true
            } else if (sawZoomed &&
                abs(state.scale - 1f) < ZoomEpsilon &&
                abs(state.offsetX) < delta &&
                abs(state.offsetY) < delta
            ) {
                sawIdentityAfterZoom = true
            }
        }
        assertTrue("expected the sequence to reach a zoomed state", sawZoomed)
        assertTrue("expected the sequence to reset to identity after zooming", sawIdentityAfterZoom)
    }

    @Test
    fun fittedContentSizeHandlesRemainingNonPositiveFallbacks() {
        assertEquals(1000f, ZoomMath.fittedContentWidth(-10f, 200f, 1000f, 500f), delta)
        assertEquals(500f, ZoomMath.fittedContentHeight(100f, 0f, 1000f, 500f), delta)
        assertEquals(500f, ZoomMath.fittedContentHeight(100f, -200f, 1000f, 500f), delta)
        assertEquals(0f, ZoomMath.fittedContentWidth(100f, 200f, 0f, 500f), delta)
        assertEquals(500f, ZoomMath.fittedContentHeight(100f, 200f, 0f, 500f), delta)
        assertEquals(0f, ZoomMath.fittedContentWidth(-100f, -200f, -1000f, -500f), delta)
        assertEquals(0f, ZoomMath.fittedContentHeight(-100f, -200f, -1000f, -500f), delta)
    }

    @Test
    fun maxOffsetWithNonFiniteScaleIsNonNegativeAndFinite() {
        assertEquals(500f, ZoomMath.maxOffsetX(Float.NaN, 1000f, 2000f), delta)
        assertEquals(4500f, ZoomMath.maxOffsetX(Float.POSITIVE_INFINITY, 1000f, 2000f), delta)
        assertEquals(500f, ZoomMath.maxOffsetX(Float.NEGATIVE_INFINITY, 1000f, 2000f), delta)
        assertEquals(0f, ZoomMath.maxOffsetY(Float.NaN, 500f, 300f), delta)
        assertEquals(500f, ZoomMath.maxOffsetY(Float.POSITIVE_INFINITY, 500f, 300f), delta)
        assertEquals(0f, ZoomMath.maxOffsetY(Float.NEGATIVE_INFINITY, 500f, 300f), delta)

        for (scale in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            val x = ZoomMath.maxOffsetX(scale, 1000f, 2000f)
            val y = ZoomMath.maxOffsetY(scale, 500f, 300f)
            assertTrue("maxOffsetX finite for $scale", x.isFinite())
            assertTrue("maxOffsetY finite for $scale", y.isFinite())
            assertTrue("maxOffsetX non-negative for $scale", x >= 0f)
            assertTrue("maxOffsetY non-negative for $scale", y >= 0f)
        }
    }

    @Test
    fun doubleTapWithContentBoundsClampsToFittedContent() {
        // Portrait content 250x500 in a 1000x500 view: no horizontal slack, 375 vertical at 2.5x.
        val rightEdge = ZoomMath.applyDoubleTap(
            state = ZoomState(),
            tapX = 950f,
            tapY = 250f,
            viewWidth = 1000f,
            viewHeight = 500f,
            contentWidth = 250f,
            contentHeight = 500f,
        )
        assertState(ZoomState(scale = 2.5f, offsetX = 0f, offsetY = 0f), rightEdge)

        val bottom = ZoomMath.applyDoubleTap(
            state = ZoomState(),
            tapX = 500f,
            tapY = 480f,
            viewWidth = 1000f,
            viewHeight = 500f,
            contentWidth = 250f,
            contentHeight = 500f,
        )
        // cy = 230, oy = 230 * (1 - 2.5) = -345, within maxOffsetY = 375.
        assertState(ZoomState(scale = 2.5f, offsetX = 0f, offsetY = -345f), bottom)
    }

    @Test
    fun doubleTapWhileZoomedWithContentBoundsResetsToIdentity() {
        val zoomed = ZoomState(scale = 2.5f, offsetX = -675f, offsetY = -345f)
        assertState(
            ZoomState(),
            ZoomMath.applyDoubleTap(
                state = zoomed,
                tapX = 950f,
                tapY = 480f,
                viewWidth = 1000f,
                viewHeight = 500f,
                contentWidth = 250f,
                contentHeight = 500f,
            ),
        )
    }

    @Test
    fun clampOffsetsHandlesNaNAndContentBounds() {
        assertState(
            ZoomState(scale = 2f, offsetX = 0f, offsetY = 0f),
            ZoomMath.clampOffsets(
                ZoomState(scale = 2f, offsetX = Float.NaN, offsetY = Float.NaN),
                viewWidth = 1000f,
                viewHeight = 500f,
                contentWidth = 250f,
                contentHeight = 500f,
            ),
        )
        assertState(
            ZoomState(scale = 2f, offsetX = 0f, offsetY = 0f),
            ZoomMath.clampOffsets(
                ZoomState(scale = 2f, offsetX = 200f, offsetY = -400f),
                viewWidth = Float.NaN,
                viewHeight = 500f,
                contentWidth = 250f,
                contentHeight = 500f,
            ),
        )
        assertState(
            ZoomState(scale = 2f, offsetX = 0f, offsetY = 0f),
            ZoomMath.clampOffsets(
                ZoomState(scale = 2f, offsetX = 200f, offsetY = -400f),
                viewWidth = 1000f,
                viewHeight = Float.NaN,
                contentWidth = 250f,
                contentHeight = 500f,
            ),
        )
        assertState(
            ZoomState(scale = 1f, offsetX = 0f, offsetY = 0f),
            ZoomMath.clampOffsets(
                ZoomState(scale = Float.NaN, offsetX = 100f, offsetY = 100f),
                viewWidth = 1000f,
                viewHeight = 500f,
                contentWidth = 250f,
                contentHeight = 500f,
            ),
        )
    }

    @Test
    fun applyTransformSeparatesNonFiniteCentroidPanAndZoomChange() {
        val base = ZoomState(scale = 2f, offsetX = 100f, offsetY = -50f)
        for (centroid in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            val result = ZoomMath.applyTransform(
                state = base,
                zoomChange = 1f,
                panX = 20f,
                panY = 10f,
                centroidX = centroid,
                centroidY = centroid,
                viewWidth = 1000f,
                viewHeight = 800f,
            )
            assertState(ZoomState(scale = 2f, offsetX = 120f, offsetY = -40f), result, "centroid=$centroid")
        }

        val nanPan = ZoomMath.applyTransform(
            state = base,
            zoomChange = 1f,
            panX = Float.NaN,
            panY = Float.NaN,
            centroidX = 500f,
            centroidY = 400f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        assertState(base, nanPan)

        val infinitePan = ZoomMath.applyTransform(
            state = base,
            zoomChange = 1f,
            panX = Float.POSITIVE_INFINITY,
            panY = Float.NEGATIVE_INFINITY,
            centroidX = 500f,
            centroidY = 400f,
            viewWidth = 1000f,
            viewHeight = 800f,
        )
        assertState(ZoomState(scale = 2f, offsetX = 500f, offsetY = -400f), infinitePan)

        val farOffsets = ZoomState(scale = 2f, offsetX = 5000f, offsetY = -5000f)
        for (zoom in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, 0f, -2f)) {
            val result = ZoomMath.applyTransform(
                state = farOffsets,
                zoomChange = zoom,
                panX = 0f,
                panY = 0f,
                centroidX = 500f,
                centroidY = 250f,
                viewWidth = 1000f,
                viewHeight = 500f,
                contentWidth = 250f,
                contentHeight = 500f,
            )
            assertState(ZoomState(scale = 2f, offsetX = 0f, offsetY = -250f), result, "zoom=$zoom")
        }
    }

    @Test
    fun randomizedSequenceWithContentBoundsKeepsOffsetsBounded() {
        val random = Random(2026)
        val viewWidth = 1000f
        val viewHeight = 500f
        val contentWidth = 250f
        val contentHeight = 500f
        val zoomChanges = listOf(0.5f, 0.8f, 1f, 1.25f, 2f, 5f, Float.NaN, -1f, 0f)
        var state = ZoomState()
        var sawZoomed = false
        var doubleTaps = 0

        repeat(500) { step ->
            state = when (random.nextInt(4)) {
                0 -> ZoomMath.applyTransform(
                    state = state,
                    zoomChange = zoomChanges[random.nextInt(zoomChanges.size)],
                    panX = random.nextFloat() * 2000f - 1000f,
                    panY = random.nextFloat() * 2000f - 1000f,
                    centroidX = random.nextFloat() * (viewWidth + 200f) - 100f,
                    centroidY = random.nextFloat() * (viewHeight + 200f) - 100f,
                    viewWidth = viewWidth,
                    viewHeight = viewHeight,
                    contentWidth = contentWidth,
                    contentHeight = contentHeight,
                )
                1 -> {
                    doubleTaps++
                    ZoomMath.applyDoubleTap(
                        state = state,
                        tapX = random.nextFloat() * viewWidth,
                        tapY = random.nextFloat() * viewHeight,
                        viewWidth = viewWidth,
                        viewHeight = viewHeight,
                        contentWidth = contentWidth,
                        contentHeight = contentHeight,
                    )
                }
                2 -> ZoomMath.clampOffsets(
                    ZoomMath.settle(state),
                    viewWidth,
                    viewHeight,
                    contentWidth,
                    contentHeight,
                )
                else -> ZoomMath.clampOffsets(
                    state,
                    viewWidth,
                    viewHeight,
                    contentWidth,
                    contentHeight,
                )
            }

            assertFalse("step $step scale NaN", state.scale.isNaN())
            assertTrue("step $step scale ${state.scale}", state.scale in MinZoom..MaxZoom)
            assertFalse("step $step offsetX NaN", state.offsetX.isNaN())
            assertFalse("step $step offsetY NaN", state.offsetY.isNaN())
            assertTrue("step $step offsetX finite", state.offsetX.isFinite())
            assertTrue("step $step offsetY finite", state.offsetY.isFinite())

            val maxX = ZoomMath.maxOffsetX(state.scale, viewWidth, contentWidth)
            val maxY = ZoomMath.maxOffsetY(state.scale, viewHeight, contentHeight)
            assertTrue(
                "step $step |offsetX|=${abs(state.offsetX)} > $maxX",
                abs(state.offsetX) <= maxX + delta,
            )
            assertTrue(
                "step $step |offsetY|=${abs(state.offsetY)} > $maxY",
                abs(state.offsetY) <= maxY + delta,
            )
            if (state.isZoomed) {
                sawZoomed = true
            }
        }

        assertTrue("expected the sequence to reach a zoomed state", sawZoomed)
        assertTrue("expected the sequence to include double taps", doubleTaps > 0)
    }
}
