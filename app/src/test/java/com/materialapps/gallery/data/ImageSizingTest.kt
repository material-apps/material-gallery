package com.materialapps.gallery.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageSizingTest {

    @Test
    fun nonPositiveInputsReturnOne() {
        assertEquals(1, sampleSizeFor(0, 100, 100))
        assertEquals(1, sampleSizeFor(100, 0, 100))
        assertEquals(1, sampleSizeFor(0, 0, 100))
        assertEquals(1, sampleSizeFor(-1, 100, 100))
        assertEquals(1, sampleSizeFor(100, -1, 100))
        assertEquals(1, sampleSizeFor(100, 100, 0))
        assertEquals(1, sampleSizeFor(100, 100, -5))
        assertEquals(1, sampleSizeFor(0, 0, 0))
    }

    @Test
    fun alreadyFittingImagesReturnOne() {
        assertEquals(1, sampleSizeFor(1, 1, 1))
        assertEquals(1, sampleSizeFor(100, 100, 200))
        assertEquals(1, sampleSizeFor(100, 200, 200))
        assertEquals(1, sampleSizeFor(200, 200, 1000))
    }

    @Test
    fun exactBoundaryReturnsOne() {
        assertEquals(1, sampleSizeFor(100, 100, 100))
        assertEquals(1, sampleSizeFor(480, 480, 480))
        assertEquals(1, sampleSizeFor(480, 320, 480))
        assertEquals(1, sampleSizeFor(320, 480, 480))
    }

    @Test
    fun doublesUntilBothDimensionsFit() {
        // Width over the limit only, height already fits.
        assertEquals(2, sampleSizeFor(960, 480, 480))
        // Height over the limit only.
        assertEquals(2, sampleSizeFor(480, 960, 480))
        // One pixel over the boundary requires the next power of two.
        assertEquals(2, sampleSizeFor(481, 480, 480))
        assertEquals(2, sampleSizeFor(480, 481, 480))
        // Integer division: 961 / 2 == 480 fits, even though the exact ratio exceeds 2.
        assertEquals(2, sampleSizeFor(961, 480, 480))
        assertEquals(2, sampleSizeFor(960, 960, 480))
    }

    @Test
    fun returnsFourForImagesNeedingTwoDoublings() {
        assertEquals(4, sampleSizeFor(1920, 1080, 480))
        assertEquals(4, sampleSizeFor(1921, 1080, 480))
        assertEquals(4, sampleSizeFor(1080, 1920, 480))
    }

    @Test
    fun returnsEightForImagesNeedingThreeDoublings() {
        assertEquals(8, sampleSizeFor(3840, 2160, 480))
        assertEquals(8, sampleSizeFor(3841, 2160, 480))
        assertEquals(8, sampleSizeFor(2160, 3840, 480))
        assertEquals(8, sampleSizeFor(961, 961, 120))
    }

    @Test
    fun smallMaxPxRequiresLargerSample() {
        assertEquals(1, sampleSizeFor(1000, 1000, 1000))
        assertEquals(2, sampleSizeFor(1001, 1000, 1000))
        assertEquals(16, sampleSizeFor(1000, 1000, 100))
        assertEquals(8, sampleSizeFor(1000, 1000, 200))
    }

    @Test
    fun hugeDimensionsAreCappedAtOneShl30() {
        assertEquals(1 shl 30, sampleSizeFor(Int.MAX_VALUE, Int.MAX_VALUE, 1))
        assertEquals(1 shl 30, sampleSizeFor(1, Int.MAX_VALUE, 1))
        assertEquals(1 shl 30, sampleSizeFor(Int.MAX_VALUE, 1, 1))
    }

    @Test
    fun largeAndExtremeDimensionsReturnExpectedSampleSizes() {
        assertEquals(2, sampleSizeFor(1921, 1920, 1920))
        // 100000 / 128 = 781 <= 1000 while 100000 / 64 = 1562 > 1000.
        assertEquals(128, sampleSizeFor(100000, 10, 1000))
        assertEquals(128, sampleSizeFor(10, 100000, 1000))
    }
}
