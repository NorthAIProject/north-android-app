package com.fernandocorreia.khepri.feature.progress.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaScore
import com.fernandocorreia.khepri.feature.progress.ui.components.LinkRow
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.TABULAR

/** One area's score: a ring, the verdict, and why. Opens the area's page, when this build has one. */
@Composable
internal fun ScoreRow(score: AreaScore, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val spoken =
        if (score.hasData) {
            stringResource(R.string.x_x_of_100_x_x, score.label, score.points, score.verdict, score.reason)
        } else {
            stringResource(R.string.x_not_enough_data, score.label)
        }
    LinkRow(onClick, modifier) {
        Row(
            Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken },
            Arrangement.spacedBy(KhepriTheme.spacing.lg),
            Alignment.CenterVertically,
        ) {
            ScoreRing(score.points.takeIf { score.hasData })
            Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(score.label, style = MaterialTheme.typography.titleMedium)
                    if (score.hasData) Eyebrow(score.verdict)
                }
                val reason = if (score.hasData) score.reason else stringResource(R.string.not_enough_logged_to_judge)
                if (reason.isNotEmpty()) QuietText(reason)
            }
        }
    }
}

/** [points] of 100 around a circle that grows with the text in it; a dash and no arc for none. */
@Composable
private fun ScoreRing(points: Int?) {
    val signal = KhepriTheme.colors.signal
    val track = KhepriTheme.colors.border
    Box(Modifier.size(with(LocalDensity.current) { RING_SIZE.toDp() }), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = RING_WIDTH.toPx()
            val stroke = Stroke(width, cap = StrokeCap.Round)
            val corner = Offset(width / 2, width / 2)
            val box = Size(size.width - width, size.height - width)
            drawArc(track, 0f, FULL_TURN, false, corner, box, style = Stroke(width))
            val share = (points ?: 0).coerceIn(0, FULL_SCORE) / FULL_SCORE.toFloat()
            if (share > 0) drawArc(signal, FROM_THE_TOP, share * FULL_TURN, false, corner, box, style = stroke)
        }
        Text(
            points?.toString() ?: "–",
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR),
            color = KhepriTheme.colors.foreground,
        )
    }
}

private val RING_SIZE = 44.sp
private val RING_WIDTH = 3.dp
private const val FULL_SCORE = 100
private const val FULL_TURN = 360f
private const val FROM_THE_TOP = -90f
