package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBounds
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBox
import com.fernandocorreia.khepri.feature.progress.domain.model.hideFace
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FaceBoxTest {
    @Test
    fun `a guess is as wide for its height on a photo of any shape`() {
        for ((width, height) in listOf(600 to 800, 800 to 600, 900 to 1600, 1600 to 900, 300 to 3000)) {
            val box = FaceBox.guess(width, height)
            assertInside(box)
            assertEquals(0.5, box.x + box.width / 2, CLOSE)
        }
        assertEquals(shape(600, 800), shape(800, 600), CLOSE)
    }

    private fun shape(width: Int, height: Int): Double =
        FaceBox.guess(width, height).let { it.width * width / (it.height * height) }

    @Test
    fun `a moved box stops at every edge`() {
        val start = FaceBox(0.4, 0.1, 0.2, 0.1)
        assertEquals(FaceBox(0.0, 0.0, 0.2, 0.1), start.moved(-5.0, -5.0))
        val far = start.moved(5.0, 5.0)
        assertEquals(1.0, far.x + far.width, CLOSE)
        assertEquals(1.0, far.y + far.height, CLOSE)
    }

    @Test
    fun `a sized box keeps its middle and its shape`() {
        val big = FaceBox(0.4, 0.4, 0.2, 0.1).sized(1.5)
        assertEquals(0.5, big.x + big.width / 2, CLOSE)
        assertEquals(0.45, big.y + big.height / 2, CLOSE)
        assertEquals(2.0, big.width / big.height, CLOSE)
    }

    @Test
    fun `a box never disappears or leaves the photo, however often it is pressed`() {
        var small = FaceBox.guess(600, 800)
        var big = small
        repeat(60) {
            small = small.sized(0.8)
            big = big.sized(1.25)
            assertInside(small)
            assertInside(big)
        }
        assertEquals(0.06, small.width, CLOSE)
        assertTrue(big.width > 0.5)
    }

    @Test
    fun `every face is covered with room for hair and chin, and none is nothing`() {
        assertNull(FaceBox.around(emptyList(), 1000, 1000))
        val one = requireNotNull(FaceBox.around(listOf(FaceBounds(400.0, 200.0, 500.0, 300.0)), 1000, 1000))
        assertTrue(one.x < 0.4 && one.x + one.width > 0.5)
        assertTrue(one.y < 0.2 && one.y + one.height > 0.3)
        val two =
            requireNotNull(
                FaceBox.around(
                    listOf(FaceBounds(400.0, 200.0, 500.0, 300.0), FaceBounds(900.0, 0.0, 1020.0, 90.0)),
                    1000,
                    1000,
                )
            )
        assertInside(two)
        assertTrue(two.x < 0.4 && two.x + two.width > 0.99)
        assertNotNull(FaceBox.around(listOf(FaceBounds(-50.0, -50.0, 2000.0, 2000.0)), 1000, 1000)?.let(::assertInside))
    }

    @Test
    fun `a hidden face is six flat blocks across and nothing outside the box changes`() {
        val width = 60
        val height = 40
        val before = IntArray(width * height) { at -> OPAQUE or (at * 7919 and 0xFFFFFF) }
        val pixels = before.copyOf()
        hideFace(pixels, width, height, FaceBox(0.1, 0.25, 0.5, 0.5))
        val across = 6 until 36
        val down = 10 until 30
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (x !in across || y !in down) assertEquals(before[y * width + x], pixels[y * width + x], "$x, $y")
            }
        }
        for (y in down) {
            val row = across.map { pixels[y * width + it] }
            assertEquals(6, row.chunked(5).onEach { block -> assertEquals(1, block.toSet().size) }.size)
        }
        assertNotEquals(before.toList(), pixels.toList())
    }

    @Test
    fun `a block is the average of what was under it`() {
        val pixels = intArrayOf(0xFF000000.toInt(), 0xFF0000FF.toInt(), 0xFF00FF00.toInt(), 0xFFFF0000.toInt())
        // Two by two pixels and a box over all of them: blocks of one pixel each stay as they are.
        hideFace(pixels, 2, 2, FaceBox(0.0, 0.0, 1.0, 1.0))
        assertEquals(0xFF0000FF.toInt(), pixels[1])
        val wide = IntArray(12) { if (it % 2 == 0) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        hideFace(wide, 12, 1, FaceBox(0.0, 0.0, 1.0, 1.0))
        assertEquals(List(12) { 0xFF7F7F7F.toInt() }, wide.toList())
    }

    @Test
    fun `a box over the very edge covers it and never reads past it`() {
        val pixels = IntArray(10 * 10) { OPAQUE or it }
        hideFace(pixels, 10, 10, FaceBox(0.95, 0.95, 0.05, 0.05))
        hideFace(pixels, 10, 10, FaceBox(0.0, 0.0, 1.0, 1.0))
        assertEquals(pixels[0], pixels[11])
    }

    private fun assertInside(box: FaceBox) {
        assertTrue(box.x >= 0 && box.y >= 0, "$box")
        assertTrue(box.x + box.width <= 1 + CLOSE && box.y + box.height <= 1 + CLOSE, "$box")
    }

    private companion object {
        const val CLOSE = 1e-6
        const val OPAQUE = 0xFF shl 24
    }
}
