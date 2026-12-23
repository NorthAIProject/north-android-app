package com.fernandocorreia.khepri.feature.nutrition.ui.goal

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.ui.DateDialog
import com.fernandocorreia.khepri.core.ui.DateRow
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.NumberField
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.feature.nutrition.domain.model.BodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.GoalChoice
import com.fernandocorreia.khepri.feature.nutrition.domain.model.GoalOptions
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MacroGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Measurements
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ErrorLine
import com.fernandocorreia.khepri.feature.nutrition.ui.components.LabeledValue
import com.fernandocorreia.khepri.feature.nutrition.ui.components.gramsText
import com.fernandocorreia.khepri.feature.nutrition.ui.components.kcalText
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun BodyAndGoalScreen(viewModel: BodyAndGoalViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BodyAndGoalContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun BodyAndGoalContent(
    state: BodyAndGoalUiState,
    onEvent: (BodyAndGoalEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionPage(
        stringResource(R.string.body_goal),
        state.page,
        onBack = { onEvent(BodyAndGoalEvent.Back) },
        onRefresh = { onEvent(BodyAndGoalEvent.Refresh) },
        tag = "body-and-goal",
        modifier = modifier.imePadding(),
    ) { loaded ->
        Body(state, onEvent)
        if (loaded.measurements != null) {
            Choices(state, loaded, onEvent)
            loaded.goal?.let { Goal(it) }
        }
    }
    if (state.open == BodyMenu.Born) {
        DateDialog(
            state.body.born,
            latest = state.today,
            onDismiss = { onEvent(BodyAndGoalEvent.Close) },
            onPick = { onEvent(BodyAndGoalEvent.Born(it)) },
            earliestYear = EARLIEST_BIRTH,
        )
    }
}

@Composable
private fun Body(state: BodyAndGoalUiState, onEvent: (BodyAndGoalEvent) -> Unit) {
    val body = state.body
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        Eyebrow(
            stringResource(R.string.body),
            Modifier.padding(horizontal = KhepriTheme.spacing.lg).semantics { heading() },
        )
        Amount(if (body.imperial) R.string.weight_lb else R.string.weight_kg, body.weight, "body-weight") {
            onEvent(BodyAndGoalEvent.Weight(it))
        }
        Amount(if (body.imperial) R.string.height_in else R.string.height_cm, body.height, "body-height") {
            onEvent(BodyAndGoalEvent.Height(it))
        }
        GroupedSection(footer = stringResource(R.string.used_for_workout_calories_and_your_macro)) {
            DateRow(
                stringResource(R.string.born),
                body.born,
                onOpen = { onEvent(BodyAndGoalEvent.Open(BodyMenu.Born)) },
                tag = "body-born",
            )
            val sexes =
                listOf(
                    Measurements.FEMALE to stringResource(R.string.female),
                    Measurements.MALE to stringResource(R.string.male),
                )
            Menu(R.string.sex, sexes, body.sex, BodyMenu.Sex, state.open, onEvent) {
                onEvent(BodyAndGoalEvent.Sex(it))
            }
            Act(R.string.save_measurements, state.canSaveBody, "save-measurements") {
                onEvent(BodyAndGoalEvent.SaveMeasurements)
            }
        }
        Failure(state, BodyWrite.Measurements)
    }
}

@Composable
private fun Amount(@StringRes label: Int, value: Double?, tag: String, onChange: (Double?) -> Unit) {
    NumberField(value, onChange, onLeave = {}, label = stringResource(label), modifier = Modifier.testTag(tag))
}

@Composable
private fun Choices(state: BodyAndGoalUiState, loaded: BodyAndGoal, onEvent: (BodyAndGoalEvent) -> Unit) {
    val choice = state.choice
    val choose = { chosen: GoalChoice -> onEvent(BodyAndGoalEvent.Choose(chosen)) }
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        GroupedSection(header = stringResource(R.string.macro_goal)) {
            val activities = loaded.options.activities.map { it to goalWord(it) }
            Menu(R.string.activity, activities, choice.activity, BodyMenu.Activity, state.open, onEvent) {
                choose(choice.copy(activity = it))
            }
            val goals = loaded.options.goals.map { it to goalWord(it) }
            Menu(R.string.goal, goals, choice.goal, BodyMenu.Goal, state.open, onEvent) {
                choose(choice.copy(goal = it))
            }
            val splits = loaded.options.splits.map { it to goalWord(it) }
            Menu(R.string.split, splits, choice.split, BodyMenu.Split, state.open, onEvent) {
                choose(choice.copy(split = it))
            }
            Act(
                if (loaded.goal == null) R.string.work_out_my_goal else R.string.work_it_out_again,
                state.canWorkOut,
                "work-out-goal",
            ) {
                onEvent(BodyAndGoalEvent.WorkOut)
            }
        }
        Failure(state, BodyWrite.Goal)
    }
}

@Composable
private fun Goal(goal: MacroGoal) {
    GroupedSection(
        Modifier.testTag("macro-goal"),
        footer = stringResource(R.string.maintenance_is_about_x_kcal_a_day, goal.maintenance.roundToInt()),
    ) {
        GroupedRow { LabeledValue(stringResource(R.string.calories), kcalText(goal.daily.calories)) }
        GroupedRow { LabeledValue(stringResource(R.string.protein_2), gramsText(goal.daily.proteinG)) }
        GroupedRow { LabeledValue(stringResource(R.string.fat_2), gramsText(goal.daily.fatG)) }
        GroupedRow { LabeledValue(stringResource(R.string.carbs_2), gramsText(goal.daily.carbG)) }
    }
}

@Composable
private fun Menu(
    @StringRes label: Int,
    options: List<Pair<String, String>>,
    chosen: String,
    menu: BodyMenu,
    open: BodyMenu?,
    onEvent: (BodyAndGoalEvent) -> Unit,
    onPick: (String) -> Unit,
) {
    MenuRow(
        stringResource(label),
        value = options.firstOrNull { it.first == chosen }?.second ?: goalWord(chosen),
        options = options,
        chosen = chosen,
        open = open == menu,
        onOpen = { onEvent(BodyAndGoalEvent.Open(menu)) },
        onDismiss = { onEvent(BodyAndGoalEvent.Close) },
        onPick = onPick,
        tag = "body-${menu.name.lowercase()}",
    )
}

/** A button as a row of its section. */
@Composable
private fun Act(@StringRes label: Int, enabled: Boolean, tag: String, onClick: () -> Unit) {
    NavigationRow(
        stringResource(label),
        onClick = onClick,
        chevron = false,
        tint = KhepriTheme.colors.signal,
        enabled = enabled,
        modifier = Modifier.testTag(tag),
    )
}

@Composable
private fun Failure(state: BodyAndGoalUiState, write: BodyWrite) {
    state.failed?.takeIf { it.write == write }?.let { ErrorLine(it.error, "body-and-goal-error") }
}

private const val EARLIEST_BIRTH = 1900

@Preview
@Composable
private fun BodyAndGoalPreview() {
    KhepriTheme { BodyAndGoalContent(previewBodyAndGoal, onEvent = {}) }
}

internal val previewBodyAndGoal =
    BodyAndGoalUiState(
        page =
            PageState(
                Loadable.Content(
                    BodyAndGoal(
                        options =
                            GoalOptions(
                                activities = listOf("sedentary", "light", "moderate", "heavy", "extra_heavy"),
                                goals = listOf("cutting", "maintenance", "bulking"),
                                splits = listOf("high_carb", "moderate_carb", "low_carb"),
                            ),
                        measurements = Measurements(72.35, 171.0, LocalDate.of(1991, 4, 2), Measurements.FEMALE),
                        goal =
                            MacroGoal(
                                BodyAndGoalUiState.USUAL_CHOICE,
                                PlanMacros(calories = 2210.0, proteinG = 138.0, carbG = 249.0, fatG = 74.0),
                                maintenance = 2210.0,
                            ),
                    )
                )
            ),
        body = BodyForm(72.4, 171.0, LocalDate.of(1991, 4, 2)),
        today = LocalDate.of(2026, 10, 14),
    )
