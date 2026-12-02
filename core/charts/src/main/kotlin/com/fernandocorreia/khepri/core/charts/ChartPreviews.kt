package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import java.time.LocalDate

/** Two weeks of a value that wanders down: what the previews and screenshot tests draw. */
internal fun sampleTrend(): List<TrendPoint> {
    val kilos = doubleArrayOf(72.9, 72.6, 72.8, 72.4, 72.1, 72.3, 71.9, 72.0, 71.7, 71.8, 71.5, 71.6, 71.2, 71.4)
    return daily(start = LocalDate.parse("2026-11-13"), values = kilos)
}

private fun daily(start: LocalDate, values: DoubleArray): List<TrendPoint> = values.mapIndexed { i, value ->
    TrendPoint(start.plusDays(i.toLong()), value)
}

@Composable
private fun ChartOnCard(appearance: Appearance) {
    KhepriTheme(appearance) {
        Surface(color = KhepriTheme.colors.card) {
            TrendLineChart(
                sampleTrend(),
                Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 12.dp),
                unit = "kg",
                color = KhepriTheme.colors.dayStand,
            )
        }
    }
}

@Preview
@Composable
private fun TrendLineChartLightPreview() {
    ChartOnCard(Appearance.Light)
}

@Preview
@Composable
private fun TrendLineChartDarkPreview() {
    ChartOnCard(Appearance.Dark)
}
