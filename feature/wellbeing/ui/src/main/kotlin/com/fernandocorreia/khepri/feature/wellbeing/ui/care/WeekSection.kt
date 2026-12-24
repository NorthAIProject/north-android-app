package com.fernandocorreia.khepri.feature.wellbeing.ui.care

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.DayBar
import com.fernandocorreia.khepri.core.charts.DayBars
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DayAmount
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** The last seven days of water and of sleep. */
@Composable
internal fun WeekSection(care: Care, modifier: Modifier = Modifier) {
    GroupedSection(modifier, header = stringResource(R.string.this_week_2)) {
        Week(stringResource(R.string.water_ml), care.waterWeek)
        Week(stringResource(R.string.sleep_h), care.sleepWeek)
    }
}

@Composable
private fun Week(title: String, days: List<DayAmount>) {
    val locale = appLocale()
    val bars = days.map { DayBar(dayName(it.label, locale), it.value, upToOneDecimal(it.value, locale)) }
    ControlRow {
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            // The chart says it with its numbers.
            Eyebrow(title, Modifier.clearAndSetSemantics {})
            DayBars(
                bars,
                description = "$title: ${bars.joinToString { "${it.label} ${it.valueText}" }}",
                modifier = Modifier.fillMaxWidth().height(if (isLargeText()) 160.dp else 120.dp),
            )
        }
    }
}

/** The server names a day in English, "Mon": here in the reader's language, or as it came. */
internal fun dayName(label: String, locale: Locale): String =
    DayOfWeek.entries
        .firstOrNull { it.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) == label }
        ?.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
        // Portugal's short names are whole words.
        ?.take(SHORT_NAME)
        ?.replaceFirstChar { it.titlecase(locale) } ?: label

private const val SHORT_NAME = 3
