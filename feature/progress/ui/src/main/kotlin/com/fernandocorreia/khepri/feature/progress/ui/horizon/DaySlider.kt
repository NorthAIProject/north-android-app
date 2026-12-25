package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndFullMonth
import com.fernandocorreia.khepri.feature.progress.domain.model.HorizonDay
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import kotlin.math.roundToInt

/**
 * The day looked at, today to twelve weeks on: a slider over the forecast's own days, daily for a fortnight and then
 * weekly, so there is no place between two of them, TalkBack moves it a day at a time and each step is felt. The day
 * above it, which the slider itself says to TalkBack, keeps to one line so the slider never moves under the finger.
 */
@Composable
internal fun DaySlider(
    days: List<HorizonDay>,
    day: HorizonDay,
    onLookAt: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val index = days.indexOf(day)
    val label = stringResource(R.string.day_to_look_at)
    val value = dayLabel(day)
    val last = (days.size - 1).coerceAtLeast(1)
    val slider = remember(last) { SliderState(steps = last - 1, trackRange = 0f..last.toFloat()) }
    slider.value = index.toFloat()
    Column(modifier.fillMaxWidth()) {
        ShrinkingText(value, MaterialTheme.typography.titleLarge, Modifier.clearAndSetSemantics {})
        Slider(
            state = slider,
            onValueChange = {
                val picked = it.roundToInt()
                if (picked != index) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onLookAt(picked)
                }
            },
            modifier =
                Modifier.testTag("horizon-day").semantics {
                    contentDescription = label
                    stateDescription = value
                },
            colors =
                SliderDefaults.colors(
                    thumbColor = KhepriTheme.colors.signal,
                    activeTrackColor = KhepriTheme.colors.signal,
                    inactiveTrackColor = KhepriTheme.colors.muted,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
        )
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            if (index > 0) {
                TextButton(
                    onClick = { onLookAt(0) },
                    modifier = Modifier.testTag("horizon-today"),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text(stringResource(R.string.back_to_today))
                }
            } else {
                QuietText(stringResource(R.string.today), Modifier.clearAndSetSemantics {})
            }
            QuietText(stringResource(R.string.text_12_wk), Modifier.clearAndSetSemantics {})
        }
    }
}

/** "Today", "In 5 days, 23 November", "In 3 weeks, 9 December". iOS says "In 1 days" and "In 1 weeks". */
@Composable
private fun dayLabel(day: HorizonDay): String {
    val date = dayAndFullMonth(day.date, appLocale())
    val weeks = day.offsetDays / DAYS_A_WEEK
    return when {
        day.offsetDays <= 0 -> stringResource(R.string.today)
        day.offsetDays == 1 -> stringResource(R.string.tomorrow_x, date)
        weeks > 1 && day.offsetDays % DAYS_A_WEEK == 0 -> stringResource(R.string.in_x_weeks_x, weeks, date)
        else -> stringResource(R.string.in_x_days_x, day.offsetDays, date)
    }
}

internal const val DAYS_A_WEEK = 7
