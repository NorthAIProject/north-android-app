package com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.WeekdayChips
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.calendarWeek
import java.time.DayOfWeek

/** The days a habit or a reminder is for. */
@Composable
internal fun DaysSection(days: Set<DayOfWeek>, onToggle: (DayOfWeek) -> Unit, modifier: Modifier = Modifier) {
    GroupedSection(modifier, header = stringResource(R.string.days_2)) {
        ControlRow { WeekdayChips(days, onToggle, order = calendarWeek(appLocale())) }
    }
}

internal fun Set<DayOfWeek>.toggled(day: DayOfWeek): Set<DayOfWeek> = if (day in this) this - day else this + day
