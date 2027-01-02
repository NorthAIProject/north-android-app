package com.fernandocorreia.khepri.feature.progress.domain.model

import kotlin.math.max
import kotlin.math.min

/**
 * The box that hides a face, as fractions of the photo: it is the same place on the preview, on the copy that is read
 * and on the copy that is kept.
 */
data class FaceBox(val x: Double, val y: Double, val width: Double, val height: Double) {
    /** Moves it, keeping all of it on the photo. */
    fun moved(dx: Double, dy: Double): FaceBox =
        copy(x = (x + dx).coerceIn(0.0, max(0.0, 1 - width)), y = (y + dy).coerceIn(0.0, max(0.0, 1 - height)))

    /** Grows or shrinks it around its middle, keeping its shape and all of it on the photo. */
    fun sized(factor: Double): FaceBox {
        val least = min(MIN_WIDTH / width, 1.0)
        val most = max(min(MAX_SIDE / width, MAX_SIDE / height), 1.0)
        val by = factor.coerceIn(least, most)
        val wide = width * by
        val tall = height * by
        return FaceBox(x + (width - wide) / 2, y + (height - tall) / 2, wide, tall).moved(0.0, 0.0)
    }

    companion object {
        private const val MIN_WIDTH = 0.06
        private const val MAX_SIDE = 0.9
        private const val HEAD_TOP = 0.03
        private const val HEAD_HEIGHT = 0.17

        /** A head's width for the height of a photo. */
        private const val HEAD_WIDTH = 0.195
        private const val WIDEST_HEAD = 0.4

        /** What a finder leaves out around a face: ears, hair and chin, in parts of the face. */
        private const val ROOM_BESIDE = 0.2
        private const val ROOM_ABOVE = 0.45
        private const val ROOM_BELOW = 0.2

        /**
         * Where a head usually is when someone fills a photo of [width] by [height] pixels; they move it from there.
         */
        fun guess(width: Int, height: Int): FaceBox {
            val wide = min(WIDEST_HEAD, HEAD_WIDTH * height / width)
            return FaceBox((1 - wide) / 2, HEAD_TOP, wide, HEAD_HEIGHT)
        }

        /** Around every one of [faces], in a photo of [width] by [height] pixels: two people are both hidden. */
        fun around(faces: List<FaceBounds>, width: Int, height: Int): FaceBox? {
            val roomy = faces.filter { it.width > 0 && it.height > 0 }.map { it.withRoom() }
            if (roomy.isEmpty()) return null
            val left = roomy.minOf { it.left }.coerceIn(0.0, width - 1.0)
            val top = roomy.minOf { it.top }.coerceIn(0.0, height - 1.0)
            val right = roomy.maxOf { it.right }.coerceIn(left + 1, width.toDouble())
            val bottom = roomy.maxOf { it.bottom }.coerceIn(top + 1, height.toDouble())
            return FaceBox(left / width, top / height, (right - left) / width, (bottom - top) / height)
        }

        private fun FaceBounds.withRoom() =
            FaceBounds(
                left - width * ROOM_BESIDE,
                top - height * ROOM_ABOVE,
                right + width * ROOM_BESIDE,
                bottom + height * ROOM_BELOW,
            )
    }
}

/** A face in pixels. */
data class FaceBounds(val left: Double, val top: Double, val right: Double, val bottom: Double) {
    val width: Double
        get() = right - left

    val height: Double
        get() = bottom - top
}
