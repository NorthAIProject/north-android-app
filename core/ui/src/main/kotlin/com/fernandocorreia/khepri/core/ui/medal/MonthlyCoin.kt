package com.fernandocorreia.khepri.core.ui.medal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.designsystem.theme.GeistFamily
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.appLocale
import java.time.DateTimeException
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The coin of a monthly challenge: a scalloped gold rim, and on its face the [month] (`YYYY-MM`) over the [target]. Its
 * text grows with the coin, not with the phone's text size.
 */
@Composable
public fun MonthlyCoin(month: String, target: Int, size: Dp, modifier: Modifier = Modifier, locked: Boolean = false) {
    val label = monthLabel(month, appLocale())
    val measurer = rememberTextMeasurer()
    val rim = remember { scallop() }
    val colors = MedalCatalog.monthly.locked(locked)
    Canvas(modifier.size(size).alpha(if (locked) MedalCatalog.LOCKED_ALPHA else 1f)) {
        inMedalBox { coin(rim, colors) }
        if (label.isNotEmpty()) {
            line(measurer, label, MedalCatalog.MONTH_SIZE, MedalCatalog.MONTH_BASELINE)
            line(measurer, target.toString(), targetSize(target), MedalCatalog.TARGET_BASELINE)
        }
    }
}

/** Measured at the size it is drawn, so its edges are sharp: [size] and [baseline] are in the coin's units. */
private fun DrawScope.line(measurer: TextMeasurer, text: String, size: Float, baseline: Float) {
    val unit = this.size.minDimension / MedalCatalog.BOX
    val style =
        TextStyle(
            color = MedalCatalog.monthlyText,
            fontFamily = GeistFamily,
            fontWeight = FontWeight(MedalCatalog.TEXT_WEIGHT),
            fontSize = (size * unit).sp,
        )
    val laidOut = measurer.measure(text, style, softWrap = false, maxLines = 1, density = Density(1f, 1f))
    val left = this.size.width / 2 - laidOut.size.width / 2f
    drawText(laidOut, topLeft = Offset(left, baseline * unit - laidOut.firstBaseline))
}

/** A long number shrinks to stay on the face. */
internal fun targetSize(target: Int): Float =
    if (target >= MedalCatalog.WIDE_TARGET) MedalCatalog.TARGET_SIZE * MedalCatalog.WIDE_TARGET_SCALE
    else MedalCatalog.TARGET_SIZE

/** "OCT", "OUT", "SEPT"; empty for a month that cannot be read. */
internal fun monthLabel(month: String, locale: Locale): String =
    try {
        DateTimeFormatter.ofPattern("LLL", locale).format(YearMonth.parse(month)).trim('.', ' ').uppercase(locale)
    } catch (expected: DateTimeException) {
        ""
    }

private fun scallop(): Path =
    Path().apply {
        repeat(MedalCatalog.BUMPS_POINTS) { index ->
            val angle = 2 * PI * index / MedalCatalog.BUMPS_POINTS
            val radius = MedalCatalog.BUMPS_RADIUS + MedalCatalog.BUMPS_DEPTH * cos(MedalCatalog.BUMPS * angle)
            val x = (MedalCatalog.BOX / 2 + radius * cos(angle)).toFloat()
            val y = (MedalCatalog.BOX / 2 + radius * sin(angle)).toFloat()
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

@Preview
@Composable
private fun MonthlyCoinPreview() {
    KhepriTheme {
        Row {
            MonthlyCoin("2026-10", target = 12, size = 96.dp)
            MonthlyCoin("2026-09", target = 150, size = 96.dp)
            MonthlyCoin("2026-09", target = 12, size = 96.dp, locked = true)
        }
    }
}
