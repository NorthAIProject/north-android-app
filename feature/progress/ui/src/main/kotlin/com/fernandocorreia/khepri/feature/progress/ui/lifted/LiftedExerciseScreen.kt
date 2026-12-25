package com.fernandocorreia.khepri.feature.progress.ui.lifted

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.charts.ChartSeries
import com.fernandocorreia.khepri.core.charts.SeriesLines
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.DatedAmount
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftedExercise
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.ChartRow
import com.fernandocorreia.khepri.feature.progress.ui.components.EstimatedMax
import com.fernandocorreia.khepri.feature.progress.ui.components.ValueRow
import com.fernandocorreia.khepri.feature.progress.ui.components.spokenSeries
import com.fernandocorreia.khepri.feature.progress.ui.components.volumeText
import com.fernandocorreia.khepri.feature.progress.ui.components.weight
import com.fernandocorreia.khepri.feature.progress.ui.components.weightText
import com.fernandocorreia.khepri.feature.progress.ui.page.AnswerScreen
import com.fernandocorreia.khepri.feature.progress.ui.page.PageEvent
import com.fernandocorreia.khepri.feature.progress.ui.page.ReloadOnStart

@Composable
fun LiftedExerciseScreen(viewModel: LiftedExerciseViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReloadOnStart { viewModel.onEvent(PageEvent.Reload) }
    LiftedExerciseContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun LiftedExerciseContent(
    state: LiftedExerciseUiState,
    onEvent: (PageEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnswerScreen(state.name, state.page, onEvent, "exercise-window", modifier) { exercise ->
        if (exercise == null) {
            GroupedSection {
                GroupedRow {
                    BodyText(stringResource(R.string.no_sets_logged_in_this_window_enter_the), quiet = true)
                }
            }
        } else {
            Exercise(exercise, state.units)
        }
    }
}

@Composable
private fun Exercise(exercise: LiftedExercise, units: StatsUnits) {
    val note = stringResource(R.string.the_best_set_of_each_day_estimated_from)
    GroupedSection(footer = if (exercise.bestE1rmKg > 0) null else note) {
        GroupedRow {
            FlowRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                BodyText(stringResource(R.string.estimated_1rm))
                EstimatedMax(exercise.bestE1rmKg, units)
            }
        }
        ValueRow(stringResource(R.string.heaviest_set), units.weightText(exercise.bestWeightKg))
        ValueRow(stringResource(R.string.sets), exercise.sets.toString())
        ValueRow(stringResource(R.string.reps), wholeNumber(exercise.reps.toDouble()))
        ValueRow(stringResource(R.string.volume), units.volumeText(exercise.volumeKg))
        ValueRow(stringResource(R.string.last_trained), abbreviatedDate(exercise.lastOn, appLocale()))
    }
    if (exercise.trend.size > 1) Trend(exercise.trend, units, note)
}

@Composable
private fun Trend(days: List<DatedAmount>, units: StatsUnits, note: String) {
    val title = stringResource(R.string.estimated_1rm)
    val locale = appLocale()
    val labels = days.map { dayAndMonth(it.date, locale) }
    val spoken = spokenSeries(title, labels, days.map { units.weightText(it.value) })
    GroupedSection(Modifier.testTag("exercise-window-trend"), header = title, footer = note) {
        ChartRow(200.dp) { size ->
            SeriesLines(
                labels,
                listOf(ChartSeries(title, days.map { units.weight(it.value) }, KhepriTheme.colors.signal)),
                description = spoken,
                valueLabel = { upToOneDecimal(it, locale) },
                modifier = size,
                dots = true,
            )
        }
    }
}
