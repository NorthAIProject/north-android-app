package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShareCard
import com.fernandocorreia.khepri.core.ui.ShareInk
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.core.ui.shareTextStyle
import com.fernandocorreia.khepri.feature.progress.domain.model.RangeBar

/**
 * The picture a forecast is shared as (iOS `HorizonShareCard`). Ranges, never single numbers, each with its track
 * record, and the disclaimer under them: a shared forecast keeps what makes it honest.
 */
@Composable
internal fun HorizonShareCard(lifts: List<SharedLift>, disclaimer: String, modifier: Modifier = Modifier) {
    ShareCard(stringResource(R.string.where_this_is_heading), detail = null, modifier, headingSize = HEADING) {
        Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            lifts.forEach { Lift(it) }
        }
        Spacer(Modifier.weight(1f))
        Text(
            disclaimer,
            Modifier.padding(bottom = 8.dp),
            style = shareTextStyle(DISCLAIMER, color = ShareInk.Faint),
            maxLines = DISCLAIMER_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Lift(lift: SharedLift) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                lift.name,
                Modifier.weight(1f).alignByBaseline(),
                style = shareTextStyle(NAME, FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                lift.range(),
                Modifier.alignByBaseline(),
                style = shareTextStyle(NAME).copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
            )
        }
        Track(lift.bar)
        Text(
            stringResource(R.string.est_1rm_in_x_weeks, lift.weeks),
            style = shareTextStyle(NOTE, color = ShareInk.Faint),
            maxLines = 1,
        )
        lift.trackRecord?.let {
            ShrinkingText(it, shareTextStyle(NOTE, color = ShareInk.Faint), fontWeight = null, minShrink = LEAST_SHRINK)
        }
    }
}

/** "139.4–142.2 kg". */
@Composable private fun SharedLift.range(): String = "${oneDecimal(low)}–${oneDecimal(high)} $unit"

/** The range on a line, and a mark where the lift is today. */
@Composable
private fun Track(bar: RangeBar) {
    Canvas(Modifier.fillMaxWidth().height(10.dp)) {
        val now = size.width * bar.now.toFloat()
        val thick = 6.dp.toPx()
        val line = 1.dp.toPx()
        drawLine(ShareInk.Ivory.copy(alpha = 0.14f), Offset(0f, center.y), Offset(size.width, center.y), line)
        drawLine(ShareInk.Ivory.copy(alpha = 0.6f), Offset(now, 0f), Offset(now, size.height), line)
        drawRoundRect(
            ShareInk.Ivory.copy(alpha = 0.9f),
            Offset(size.width * bar.low.toFloat(), center.y - thick / 2),
            Size((size.width * (bar.high - bar.low).toFloat()).coerceAtLeast(thick), thick),
            CornerRadius(thick / 2),
        )
    }
}

/** The same in words, for when no picture can be made. */
@Composable
internal fun inWords(lifts: List<SharedLift>, disclaimer: String): String {
    val rows = lifts.map { "${it.name}: ${it.range()} · ${stringResource(R.string.est_1rm_in_x_weeks, it.weeks)}" }
    return (listOf(stringResource(R.string.where_this_is_heading)) + rows + disclaimer).joinToString("\n")
}

private const val DISCLAIMER_LINES = 4
private const val HEADING = 28
private const val NAME = 15
private const val NOTE = 12
private const val DISCLAIMER = 11
private const val LEAST_SHRINK = 0.8f

@Preview
@Composable
private fun HorizonShareCardPreview() {
    HorizonShareCard(previewHorizon.sharedLifts(), previewHorizon.disclaimer)
}
