package com.materialapps.gallery.data

/**
 * Returns the power-of-two subsampling factor (`inSampleSize`) for decoding an image of
 * [width] x [height] so each dimension divided by the factor is at most [maxPx].
 *
 * Returns 1 when any input is non-positive (no subsampling possible or needed). The
 * factor is capped at `1 shl 30` to stay a valid positive `Int`.
 */
fun sampleSizeFor(width: Int, height: Int, maxPx: Int): Int {
    if (width <= 0 || height <= 0 || maxPx <= 0) return 1
    var sample = 1
    while (sample <= (1 shl 29) && (width / sample > maxPx || height / sample > maxPx)) {
        sample = sample shl 1
    }
    return sample
}
