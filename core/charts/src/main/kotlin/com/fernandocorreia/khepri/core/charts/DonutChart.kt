package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription

/**
 * Parts of a whole as a ring, clockwise from the top in the order given, as large as fits. Nothing above zero draws
 * nothing. Accessibility services read [description] and nothing else.
 */
@Composable
public fun DonutChart(slices: List<DonutSlice>, description: String, modifier: Modifier = Modifier) {
    val arcs = remember(slices) { sweeps(slices.map { it.value }) }
    if (arcs.isEmpty()) {
        Box(modifier)
        return
    }
    Canvas(modifier.clearAndSetSemantics { contentDescription = description }) {
        val outer = size.minDimension
        val thickness = outer * RING_SHARE
        val inner = outer - thickness
        val corner = Offset((size.width - inner) / 2, (size.height - inner) / 2)
        val gap = if (arcs.count { it.second > 0 } > 1) GAP_DEGREES else 0f
        arcs.forEachIndexed { index, (start, sweep) ->
            if (sweep <= 0f) return@forEachIndexed
            drawArc(
                color = slices[index].color,
                startAngle = TOP + start + gap / 2,
                sweepAngle = (sweep - gap).coerceAtLeast(MIN_SWEEP),
                useCenter = false,
                topLeft = corner,
                size = Size(inner, inner),
                style = Stroke(thickness),
            )
        }
    }
}

/** Where each value starts on the ring and how far it reaches, in degrees; empty when nothing is above zero. */
internal fun sweeps(values: List<Double>): List<Pair<Float, Float>> {
    val total = values.sumOf { it.coerceAtLeast(0.0) }
    if (total <= 0) return emptyList()
    var start = 0f
    return values.map { value ->
        val sweep = (value.coerceAtLeast(0.0) / total * FULL_CIRCLE).toFloat()
        (start to sweep).also { start += sweep }
    }
}

private const val FULL_CIRCLE = 360.0
private const val TOP = -90f
private const val GAP_DEGREES = 1.5f
private const val MIN_SWEEP = 0.5f
private const val RING_SHARE = 0.2f
