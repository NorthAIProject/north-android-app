package com.fernandocorreia.khepri.feature.reviews.ui.recap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.AreaBars
import com.fernandocorreia.khepri.core.charts.AreaColors
import com.fernandocorreia.khepri.core.charts.AreaLegend
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShareCard
import com.fernandocorreia.khepri.core.ui.ShareInk
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.shareTextStyle
import com.fernandocorreia.khepri.core.ui.weekdayInitial
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.reviews.domain.model.Recap
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange
import java.time.LocalDate

/** The picture a recap is shared as (iOS `RecapShareCard`): four figures and the days, no names and no weights. */
@Composable
internal fun RecapShareCard(recap: Recap, range: RecapRange, modifier: Modifier = Modifier) {
    val locale = appLocale()
    ShareCard(stringResource(range.heading), recap.period(), modifier) {
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Figure(recap.totals.activeDays, stringResource(R.string.active_days), Modifier.weight(1f))
                Figure(recap.totals.workouts, stringResource(R.string.workouts), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Figure(recap.totals.checkIns, stringResource(R.string.check_ins), Modifier.weight(1f))
                Figure(recap.totals.sets, stringResource(R.string.sets), Modifier.weight(1f))
            }
        }
        Days(recap) { weekdayInitial(it.dayOfWeek, locale) }
    }
}

/** The app's own area colours, on the picture's dark ground. */
private val colors =
    AreaColors(
        training = ShareInk.colors.train,
        food = ShareInk.colors.dayFood,
        checkIn = ShareInk.colors.ember,
        track = ShareInk.Ink.copy(alpha = 0.14f),
        label = ShareInk.Quiet,
    )

@Composable
private fun ColumnScope.Days(recap: Recap, letter: (LocalDate) -> String) {
    Spacer(Modifier.weight(1f))
    AreaBars(
        recap.bars(letter),
        recap.activeInWords(),
        height = 64.dp,
        modifier = Modifier.fillMaxWidth(),
        colors = colors,
        labelStyle = shareTextStyle(LABEL),
    )
    AreaLegend(
        stringResource(R.string.training),
        stringResource(R.string.food),
        stringResource(R.string.check_in_3),
        Modifier.padding(top = 10.dp),
        colors,
        shareTextStyle(LEGEND),
    )
    Spacer(Modifier.padding(top = 14.dp))
}

@Composable
private fun Figure(value: Int, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            wholeNumber(value.toDouble()),
            style = shareTextStyle(FIGURE, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum"),
        )
        Text(label, style = shareTextStyle(FIGURE_LABEL, color = ShareInk.Quiet), maxLines = 1)
    }
}

private const val FIGURE = 32
private const val FIGURE_LABEL = 14
private const val LEGEND = 13
private const val LABEL = 12

@Preview
@Composable
private fun RecapShareCardPreview() {
    RecapShareCard(previewRecap, RecapRange.Week)
}
