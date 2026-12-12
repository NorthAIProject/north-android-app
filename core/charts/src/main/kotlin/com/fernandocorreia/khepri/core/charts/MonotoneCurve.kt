package com.fernandocorreia.khepri.core.charts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import kotlin.math.sqrt

/** One cubic Bézier piece of the line, from [start] to [end]. */
internal data class CurveSegment(val start: Offset, val control1: Offset, val control2: Offset, val end: Offset)

/**
 * A Fritsch–Carlson monotone cubic through [points], in drawing order (iOS `.monotone`): between two points the curve
 * never rises above the higher or dips below the lower, a flat stretch stays flat, and a steady fall reads as a slope
 * rather than stairs. Two points sharing an x join with a straight segment.
 */
internal fun monotoneSegments(points: List<Offset>): List<CurveSegment> {
    if (points.size < 2) return emptyList()
    val secants = points.zipWithNext(::slope)
    val tangents =
        FloatArray(points.size) { i ->
            when (i) {
                0 -> secants.first()
                points.lastIndex -> secants.last()
                else -> if (secants[i - 1] * secants[i] <= 0f) 0f else (secants[i - 1] + secants[i]) / 2
            }
        }
    secants.forEachIndexed { k, secant ->
        if (secant == 0f) {
            tangents[k] = 0f
            tangents[k + 1] = 0f
        } else {
            val alpha = tangents[k] / secant
            val beta = tangents[k + 1] / secant
            val length = alpha * alpha + beta * beta
            if (length > MONOTONE_RADIUS_SQUARED) {
                val tau = THIRDS / sqrt(length)
                tangents[k] = tau * alpha * secant
                tangents[k + 1] = tau * beta * secant
            }
        }
    }
    return points.zipWithNext().mapIndexed { k, (start, end) ->
        val third = (end.x - start.x) / THIRDS
        CurveSegment(
            start,
            Offset(start.x + third, start.y + tangents[k] * third),
            Offset(end.x - third, end.y - tangents[k + 1] * third),
            end,
        )
    }
}

private fun slope(from: Offset, to: Offset): Float {
    val run = to.x - from.x
    return if (run == 0f) 0f else (to.y - from.y) / run
}

private const val MONOTONE_RADIUS_SQUARED = 9f
private const val THIRDS = 3f

/** Draws the line through [monotoneSegments] instead of Vico's cubic, which flattens at every point. */
internal object MonotoneInterpolator : LineCartesianLayer.Interpolator {
    override fun interpolate(
        context: CartesianDrawingContext,
        path: Path,
        points: List<Offset>,
        visibleIndexRange: IntRange,
    ) {
        if (visibleIndexRange.isEmpty()) return
        val segments = monotoneSegments(points)
        val first = points[visibleIndexRange.first]
        path.moveTo(first.x, first.y)
        for (k in visibleIndexRange.first until visibleIndexRange.last) {
            val segment = segments[k]
            path.cubicTo(
                segment.control1.x,
                segment.control1.y,
                segment.control2.x,
                segment.control2.y,
                segment.end.x,
                segment.end.y,
            )
        }
    }
}
