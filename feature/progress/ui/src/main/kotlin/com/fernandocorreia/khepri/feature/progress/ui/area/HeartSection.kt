package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.Sparkline
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.CardioPage
import com.fernandocorreia.khepri.feature.progress.domain.model.DatedAmount
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.TABULAR

/** Resting heart rate, its variability and VO2 max: the latest of each over the shape of the window. */
@Composable
internal fun HeartSection(page: CardioPage) {
    if (page.restingHeartRate.isEmpty() && page.hrv.isEmpty() && page.vo2Max.isEmpty()) return
    GroupedSection(Modifier.testTag("area-heart"), header = stringResource(R.string.heart)) {
        HeartRow(R.string.resting_heart_rate, page.restingHeartRate) {
            stringResource(R.string.value_bpm, wholeNumber(it))
        }
        HeartRow(R.string.hrv, page.hrv) { stringResource(R.string.value_ms, wholeNumber(it)) }
        HeartRow(R.string.vo2_max, page.vo2Max) { oneDecimal(it) }
    }
}

@Composable
private fun HeartRow(@StringRes title: Int, days: List<DatedAmount>, text: @Composable (Double) -> String) {
    val latest = days.lastOrNull() ?: return
    GroupedRow {
        Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                BodyText(stringResource(title))
                Text(
                    text(latest.value),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR),
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
            if (days.size > 1) {
                Sparkline(
                    days.map { it.value },
                    Modifier.fillMaxWidth().height(60.dp),
                    color = KhepriTheme.colors.dayMove,
                )
            }
        }
    }
}
