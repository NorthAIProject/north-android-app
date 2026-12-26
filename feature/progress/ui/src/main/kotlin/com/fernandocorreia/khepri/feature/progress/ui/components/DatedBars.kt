package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.ChartSeries
import com.fernandocorreia.khepri.core.charts.SeriesBars
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.DatedAmount

/** A bar a day or a week of [amounts] under its date. [value] is how high one stands, [text] how it is said. */
@Composable
internal fun DatedBars(
    title: String,
    amounts: List<DatedAmount>,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
    value: (Double) -> Double = { it },
    target: Double? = null,
    faded: Set<Int> = emptySet(),
    text: @Composable (Double) -> String,
) {
    val locale = appLocale()
    val labels = amounts.map { dayAndMonth(it.date, locale) }
    val spoken = spokenSeries(title, labels, amounts.map { text(it.value) })
    ChartRow(height) { size ->
        SeriesBars(
            labels,
            listOf(ChartSeries(title, amounts.map { value(it.value) }, color)),
            description = spoken,
            valueLabel = { upToOneDecimal(it, locale) },
            modifier = modifier.then(size),
            target = target,
            faded = faded,
        )
    }
}
