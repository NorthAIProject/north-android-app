package com.fernandocorreia.khepri.feature.wellbeing.ui.care

import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DayAmount
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Drink
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Habit
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Night
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Reminder
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Water
import java.time.Instant

@Composable
fun CareScreen(viewModel: CareViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CareContent(state, viewModel::onEvent, modifier)
}

@Composable
fun CareContent(state: CareUiState, onEvent: (CareEvent) -> Unit, modifier: Modifier = Modifier) {
    SectionPage(
        title = stringResource(R.string.care),
        page = state.page,
        onBack = { onEvent(CareEvent.Back) },
        onRefresh = { onEvent(CareEvent.Refresh) },
        tag = "care",
        modifier = modifier.imePadding(),
    ) { care ->
        WaterSection(care.water, state, onEvent)
        NightSection(care.lastNight, onEvent)
        HabitSection(care.habits, state, onEvent)
        ReminderSection(care.reminders, state, onEvent)
        if (care.hasWeek) WeekSection(care)
    }
}

/** Why the last change in [part] was not made, as a row of its section. */
@Composable
internal fun RefusalRow(state: CareUiState, part: CarePart, modifier: Modifier = Modifier) {
    val refusal = state.refusal?.takeIf { it.part == part } ?: return
    ControlRow(modifier) { ErrorLine(refusal.error, "care-error-${part.name.lowercase()}") }
}

@Preview
@Composable
private fun CarePreview() {
    KhepriTheme { CareContent(CareUiState(PageState(Loadable.Content(previewCare))), onEvent = {}) }
}

internal val previewNight = Night(minutes = 452, quality = 4, bedtime = "23:10", wakeTime = "06:45", notes = "Hot")

internal val previewCare =
    Care(
        Water(
            totalMl = 1250,
            targetMl = 2500,
            listOf(
                Drink("glass", 250, Instant.parse("2026-10-14T07:05:00Z")),
                Drink("bottle", 1000, Instant.parse("2026-10-14T11:40:00Z")),
            ),
        ),
        previewNight,
        listOf(
            Habit("stretch", "Stretch 10 minutes", streak = 4, doneToday = true, scheduledToday = true),
            Habit("read", "Read before bed", streak = 0, doneToday = false, scheduledToday = true),
            Habit("call", "Call home", streak = 0, doneToday = false, scheduledToday = false),
        ),
        listOf(
            Reminder("protein", "Protein after training", "19:30", enabled = true, due = true),
            Reminder("tea", "Last coffee", "14:00", enabled = false, due = false),
        ),
        week(2100.0, 0.0, 1750.0, 3200.0, 2500.0, 900.0, 1250.0),
        week(7.1, 6.5, 0.0, 8.0, 7.75, 6.9, 7.53),
    )

private fun week(vararg values: Double) =
    listOf("Thu", "Fri", "Sat", "Sun", "Mon", "Tue", "Wed").zip(values.toList()) { day, value -> DayAmount(day, value) }
