package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance

@Composable
private fun Weeks(appearance: Appearance) {
    PreviewCard(appearance) {
        WeekColumns(
            samplePlanWeeks(),
            "Planned and done sessions by week",
            Modifier.fillMaxWidth().height(140.dp),
            samplePlanRules(),
        )
        LoadBars(sampleLoadWeeks(), "Working sets by week", sampleValueLabel, previewChart)
        DayBars(sampleDays(), "Water by day", previewChart)
    }
}

@Preview
@Composable
private fun WeeksLightPreview() {
    Weeks(Appearance.Light)
}

@Preview
@Composable
private fun WeeksDarkPreview() {
    Weeks(Appearance.Dark)
}

@Preview(fontScale = 2f)
@Composable
private fun WeeksLargeTextPreview() {
    Weeks(Appearance.Light)
}
