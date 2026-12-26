package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingPage
import com.fernandocorreia.khepri.feature.progress.ui.components.ChangeText
import com.fernandocorreia.khepri.feature.progress.ui.components.Figure
import com.fernandocorreia.khepri.feature.progress.ui.components.FigureGrid
import com.fernandocorreia.khepri.feature.progress.ui.components.SegmentSection
import com.fernandocorreia.khepri.feature.progress.ui.components.SeriesSection
import com.fernandocorreia.khepri.feature.progress.ui.components.ValueRow
import com.fernandocorreia.khepri.feature.progress.ui.components.kcalText

@Composable
internal fun TrainingArea(page: TrainingPage, state: AreaUiState, onRetryLifting: () -> Unit, open: (Route) -> Unit) {
    GroupedSection {
        FigureGrid(
            listOf(
                Figure(stringResource(R.string.sessions), page.sessionCount.toString()),
                Figure(stringResource(R.string.time), page.totalTime),
                Figure(stringResource(R.string.burned), kcalText(page.calories)),
            )
        )
        page.change?.let { GroupedRow { ChangeText(it) } }
    }
    page.plan?.let { PlanWeek(it) }
    page.lastWorkout?.let { LastWorkoutSection(it, state.units) }
    SeriesSection(stringResource(R.string.calories_burned), page.burn, color = KhepriTheme.colors.dayMove)
    SegmentSection(stringResource(R.string.activities), page.kinds)
    LiftingSections(state.lifting, state.units, state.range, onRetryLifting, open)
    if (page.sessions.isNotEmpty()) {
        GroupedSection(Modifier.testTag("area-sessions"), header = stringResource(R.string.sessions)) {
            page.sessions.forEach { session ->
                ValueRow(
                    session.name,
                    session.duration,
                    note = "${abbreviatedDate(session.at, state.zone)}, ${timeOfDay(session.at, state.zone)}",
                )
            }
        }
    }
}
