package com.fernandocorreia.khepri.feature.progress.domain.model

import kotlin.math.ceil
import kotlin.math.min

/** Blocks across a hidden face: few enough that nothing of it can be told. */
private const val BLOCKS_ACROSS = 6
private const val RED = 16
private const val GREEN = 8
private const val BYTE = 0xFF
private const val OPAQUE = 0xFF shl 24

/**
 * Hides what is under [box] in a picture of ARGB [pixels], in rows of [width]: each of a few flat blocks is the average
 * of what was there. Every pixel the box touches is covered.
 */
fun hideFace(pixels: IntArray, width: Int, height: Int, box: FaceBox) {
    val left = (box.x * width).toInt().coerceIn(0, width - 1)
    val top = (box.y * height).toInt().coerceIn(0, height - 1)
    val right = ceil((box.x + box.width) * width).toInt().coerceIn(left + 1, width)
    val bottom = ceil((box.y + box.height) * height).toInt().coerceIn(top + 1, height)
    val block = ceil((right - left) / BLOCKS_ACROSS.toDouble()).toInt().coerceAtLeast(1)
    for (y in top until bottom step block) {
        for (x in left until right step block) {
            flatten(pixels, width, x until min(x + block, right), y until min(y + block, bottom))
        }
    }
}

private fun flatten(pixels: IntArray, width: Int, across: IntRange, down: IntRange) {
    var red = 0L
    var green = 0L
    var blue = 0L
    for (y in down) {
        for (x in across) {
            val color = pixels[y * width + x]
            red += (color shr RED) and BYTE
            green += (color shr GREEN) and BYTE
            blue += color and BYTE
        }
    }
    val count = across.count().toLong() * down.count()
    val flat = OPAQUE or part(red / count, RED) or part(green / count, GREEN) or part(blue / count, 0)
    for (y in down) pixels.fill(flat, y * width + across.first, y * width + across.last + 1)
}

private fun part(value: Long, at: Int): Int = value.toInt() shl at
