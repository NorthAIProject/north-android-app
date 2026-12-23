package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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

@Composable
internal fun PreviewCard(appearance: Appearance, content: @Composable () -> Unit) {
    KhepriTheme(appearance) {
        Surface(color = KhepriTheme.colors.card) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { content() }
        }
    }
}

internal val previewChart = Modifier.fillMaxWidth().height(180.dp)

@Composable
private fun MarkedLines(appearance: Appearance) {
    PreviewCard(appearance) {
        MarkedLineChart(
            sampleLift(),
            "Estimated max by day",
            sampleDateLabel,
            sampleValueLabel,
            previewChart,
            rules = sampleRules(),
        )
        MarkedLineChart(
            sampleWeightTrend(),
            "Weight by day",
            sampleDateLabel,
            sampleValueLabel,
            previewChart,
            sampleWeighIns(),
        )
    }
}

@Preview
@Composable
private fun MarkedLineChartLightPreview() {
    MarkedLines(Appearance.Light)
}

@Preview
@Composable
private fun MarkedLineChartDarkPreview() {
    MarkedLines(Appearance.Dark)
}

@Preview(fontScale = 2f)
@Composable
private fun MarkedLineChartLargeTextPreview() {
    MarkedLines(Appearance.Light)
}

@Composable
private fun Bars(appearance: Appearance) {
    PreviewCard(appearance) {
        BandBarChart(sampleBandRows())
        PairedBars(samplePush(), samplePull(), "Push 24 sets, pull 19 sets")
    }
}

@Preview
@Composable
private fun BarsLightPreview() {
    Bars(Appearance.Light)
}

@Preview
@Composable
private fun BarsDarkPreview() {
    Bars(Appearance.Dark)
}

@Preview(fontScale = 2f)
@Composable
private fun BarsLargeTextPreview() {
    Bars(Appearance.Light)
}
