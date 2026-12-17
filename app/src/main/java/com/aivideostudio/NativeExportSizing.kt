package com.aivideostudio

import kotlin.math.roundToInt

/** Pure, unit-testable calculations shared by the native MP4 export path. */
object NativeExportSizing {
    fun outputDimensions(outputWidth: Int, sourceWidth: Int, sourceHeight: Int): Pair<Int, Int> {
        require(outputWidth in 256..1920) { "Output width must be 256–1920 pixels." }
        require(sourceWidth > 0 && sourceHeight > 0) { "Source dimensions must be positive." }
        val width = if (outputWidth % 2 == 0) outputWidth else outputWidth - 1
        val rawHeight = (width.toDouble() * sourceHeight / sourceWidth).roundToInt().coerceAtLeast(2)
        val height = if (rawHeight % 2 == 0) rawHeight else rawHeight + 1
        return width to height
    }

    fun requestedVideoBitrate(targetSizeMb: Double, durationMs: Long, removeAudio: Boolean): Int? {
        if (targetSizeMb == 0.0) return null
        require(targetSizeMb.isFinite() && targetSizeMb in 1.0..500.0) { "Target size must be 1–500 MB." }
        require(durationMs > 0L) { "Duration must be positive." }
        val targetBytes = targetSizeMb * 1_000_000.0
        val audioBudget = if (removeAudio) 0.0 else 128_000.0
        return (((targetBytes * 8.0 * 0.90) / (durationMs / 1000.0)) - audioBudget)
            .toLong().coerceIn(150_000L, 20_000_000L).toInt()
    }
}
