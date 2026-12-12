package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/**
 * iOS `Hypnogram`: one bar per block on its stage's row, awake on top. A drawing only; the stage rows carry the text.
 */
@Composable
internal fun Hypnogram(blocks: List<HypnogramBlock>, modifier: Modifier = Modifier) {
    val colors = blocks.map { stageColor(it.stage) }
    Canvas(modifier.clearAndSetSemantics {}) {
        val rowHeight = size.height / STAGE_ROWS
        val corner = CornerRadius(1.5.dp.toPx())
        blocks.zip(colors).forEach { (block, color) ->
            drawRoundRect(
                color = color,
                topLeft = Offset((block.start * size.width).toFloat(), block.row * rowHeight),
                size = Size(maxOf((block.width * size.width).toFloat(), 2.dp.toPx()), rowHeight * BAR_SHARE),
                cornerRadius = corner,
            )
        }
    }
}

private const val BAR_SHARE = 0.8f

@Preview
@Composable
private fun HypnogramPreview() {
    KhepriTheme {
        previewDay().sleep?.let { Hypnogram(hypnogram(it), Modifier.fillMaxWidth().height(64.dp)) }
    }
}
