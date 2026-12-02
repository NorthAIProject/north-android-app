package com.fernandocorreia.khepri.core.charts

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonotoneCurveTest {
    private fun curve(vararg points: Pair<Float, Float>) = monotoneSegments(points.map { (x, y) -> Offset(x, y) })

    private fun CurveSegment.y(t: Float): Float {
        val u = 1 - t
        return u * u * u * start.y + 3 * u * u * t * control1.y + 3 * u * t * t * control2.y + t * t * t * end.y
    }

    private fun CurveSegment.samples(): List<Float> = (0..SAMPLES).map { y(it.toFloat() / SAMPLES) }

    private fun assertWithinEnds(segments: List<CurveSegment>) = segments.forEach { segment ->
        val low = minOf(segment.start.y, segment.end.y) - EPSILON
        val high = maxOf(segment.start.y, segment.end.y) + EPSILON
        assertTrue("$segment overshoots", segment.samples().all { it in low..high })
    }

    @Test
    fun `steadily falling data falls all the way, never overshooting a reading`() {
        val segments = curve(0f to 10f, 2f to 14f, 3f to 16f, 6f to 22f, 8f to 25f, 11f to 31f, 13f to 34f)
        assertWithinEnds(segments)
        val ys = segments.flatMap { it.samples() }
        assertTrue(ys.zipWithNext().all { (a, b) -> b >= a - EPSILON })
    }

    @Test
    fun `a peak and a dip stay between their readings`() {
        assertWithinEnds(curve(0f to 5f, 1f to 1f, 2f to 9f, 3f to 2f, 5f to 2.5f, 6f to 8f))
    }

    @Test
    fun `a flat stretch stays flat`() {
        val flat = curve(0f to 4f, 1f to 7f, 2f to 7f, 3f to 2f)[1]
        assertEquals(listOf(7f, 7f), listOf(flat.control1.y, flat.control2.y))
        assertTrue(flat.samples().all { abs(it - 7f) < EPSILON })
    }

    @Test
    fun `one point draws no curve, and two draw a straight line`() {
        assertEquals(emptyList<CurveSegment>(), curve(3f to 4f))
        val line = curve(0f to 0f, 3f to 6f).single()
        assertEquals(Offset(1f, 2f), line.control1)
        assertEquals(Offset(2f, 4f), line.control2)
    }

    @Test
    fun `two readings at one moment join without breaking the line`() {
        val segments = curve(0f to 1f, 2f to 3f, 2f to 5f, 4f to 6f)
        assertTrue(segments.all { s -> listOf(s.control1, s.control2).all { it.x.isFinite() && it.y.isFinite() } })
        assertWithinEnds(segments)
    }

    private companion object {
        const val SAMPLES = 50
        const val EPSILON = 1e-4f
    }
}
