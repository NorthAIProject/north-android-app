package com.fernandocorreia.khepri.feature.progress.ui.activity

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.core.ui.durationText
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityHabit
import com.fernandocorreia.khepri.feature.progress.domain.model.BestUnit
import com.fernandocorreia.khepri.feature.progress.domain.model.PersonalBest
import com.fernandocorreia.khepri.feature.progress.domain.model.Rate
import com.fernandocorreia.khepri.feature.progress.ui.components.ValueRow
import com.fernandocorreia.khepri.feature.progress.ui.components.clockText
import com.fernandocorreia.khepri.feature.progress.ui.components.kmText
import com.fernandocorreia.khepri.feature.progress.ui.components.rateText
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
internal fun Bests(bests: List<PersonalBest>) {
    val locale = appLocale()
    GroupedSection(Modifier.testTag("activity-bests"), header = stringResource(R.string.bests)) {
        bests.forEach { ValueRow(it.label, bestText(it), note = dayAndMonth(it.date, locale)) }
    }
}

@Composable
private fun bestText(best: PersonalBest): String =
    when (best.unit) {
        BestUnit.Seconds -> clockText(best.value)
        BestUnit.Kilometres -> kmText(best.value)
        BestUnit.KilometresPerHour -> rateText(Rate.Speed(best.value))
        BestUnit.Metres -> stringResource(R.string.value_metres, wholeNumber(best.value))
        BestUnit.Minutes -> durationText(best.value.toInt())
        BestUnit.Other -> upToOneDecimal(best.value, appLocale())
    }

/** "Usually Tuesdays, around 7:00." The server names the day in English whatever the language. */
@Composable
internal fun habitText(habit: ActivityHabit): String {
    val locale = appLocale()
    val day =
        DayOfWeek.entries
            .firstOrNull { it.getDisplayName(TextStyle.FULL, Locale.ENGLISH) == habit.day }
            ?.getDisplayName(TextStyle.FULL, locale) ?: habit.day
    val hour = habit.hour ?: return stringResource(R.string.usually_x_s, day)
    val time = timeOfDay(Instant.EPOCH.plus(hour.toLong(), ChronoUnit.HOURS), ZoneOffset.UTC)
    return stringResource(R.string.usually_x_s_around_x, day, time)
}
