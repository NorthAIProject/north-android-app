package com.fernandocorreia.khepri.feature.wellbeing.ui.care

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.durationText
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Night
import java.time.LocalTime
import java.time.format.DateTimeParseException

/** Last night's sleep, and the way to log or change it. */
@Composable
internal fun NightSection(night: Night?, onEvent: (CareEvent) -> Unit, modifier: Modifier = Modifier) {
    GroupedSection(modifier, header = stringResource(R.string.last_night)) {
        if (night != null) {
            FactRow(stringResource(R.string.slept), durationText(night.minutes), "care-slept")
            night.quality?.let {
                FactRow(stringResource(R.string.quality), stringResource(R.string.x_of_5, it), "care-quality")
            }
            inBed(night)?.let { FactRow(stringResource(R.string.in_bed), it, "care-in-bed") }
        }
        NavigationRow(
            stringResource(if (night == null) R.string.log_last_night else R.string.change),
            onClick = { onEvent(CareEvent.LogNight) },
            chevron = false,
            tint = KhepriTheme.colors.signal,
            modifier = Modifier.testTag("care-log-night"),
        )
    }
}

@Composable
private fun inBed(night: Night): String? {
    val bedtime = night.bedtime ?: return null
    return night.wakeTime?.let { stringResource(R.string.x_x, clockText(bedtime), clockText(it)) }
}

/** iOS `LabeledContent`; the value goes under its label when text is large. */
@Composable
private fun FactRow(label: String, value: String, tag: String) {
    val isUnder = isLargeText()
    GroupedRow(Modifier.testTag(tag)) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (isUnder) FactValue(value)
        }
        if (!isUnder) FactValue(value)
    }
}

@Composable
private fun FactValue(value: String) {
    Text(
        value,
        style = MaterialTheme.typography.bodyLarge,
        color = KhepriTheme.colors.mutedForeground,
        textAlign = TextAlign.End,
    )
}

/** The server's "HH:mm" as the device writes times; anything else as it came. */
@Composable internal fun clockText(time: String): String = parsedTime(time)?.let { timeOfDay(it) } ?: time

private fun parsedTime(time: String): LocalTime? =
    try {
        LocalTime.parse(time)
    } catch (_: DateTimeParseException) {
        null
    }
