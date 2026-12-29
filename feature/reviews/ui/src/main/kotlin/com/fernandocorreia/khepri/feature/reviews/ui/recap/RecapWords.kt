package com.fernandocorreia.khepri.feature.reviews.ui.recap

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.charts.AreaBar
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.daySpan
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.reviews.domain.model.Recap
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange
import java.time.LocalDate

internal val RecapRange.title: Int
    @StringRes
    get() =
        when (this) {
            RecapRange.Week -> R.string.text_7_days
            RecapRange.Month -> R.string.text_30_days
        }

internal val RecapRange.heading: Int
    @StringRes
    get() =
        when (this) {
            RecapRange.Week -> R.string.last_7_days
            RecapRange.Month -> R.string.last_30_days
        }

@Composable internal fun Recap.period(): String = daySpan(since, until, appLocale())

/** The recap in one line for a message: "label: value", so no language needs plural rules, and no zeros. */
@Composable
internal fun Recap.inWords(range: RecapRange): String {
    val numbers =
        listOf(
                R.string.active_days to totals.activeDays,
                R.string.workouts to totals.workouts,
                R.string.sets to totals.sets,
                R.string.foods_logged to totals.foodLogs,
                R.string.check_ins to totals.checkIns,
            )
            .filter { (label, value) -> value > 0 || label == R.string.active_days }
            .map { (label, value) -> "${stringResource(label)}: ${wholeNumber(value.toDouble())}" }
    val said =
        when (range) {
            RecapRange.Week -> R.string.my_last_7_days_on_rumosol_x
            RecapRange.Month -> R.string.my_last_30_days_on_rumosol_x
        }
    return stringResource(said, numbers.joinToString(" · "))
}

@Composable
internal fun Recap.activeInWords(): String =
    stringResource(R.string.active_on_x_of_x_days, days.count { it.areas > 0 }, days.size)

/** A bar a day, with its [letter] under it while there is room for one each. */
internal fun Recap.bars(letter: (LocalDate) -> String): List<AreaBar> = days.map {
    AreaBar(it.trained, it.ate, it.checkedIn, letter(it.date).takeIf { days.size <= LABELLED_DAYS })
}

private const val LABELLED_DAYS = 7
