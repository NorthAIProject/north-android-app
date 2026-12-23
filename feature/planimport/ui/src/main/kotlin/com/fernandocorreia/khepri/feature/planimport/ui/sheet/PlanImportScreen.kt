package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.planimport.ui.meal.MealReviewActions
import com.fernandocorreia.khepri.feature.planimport.ui.meal.mealReview
import com.fernandocorreia.khepri.feature.planimport.ui.source.PlanSourceSheet
import com.fernandocorreia.khepri.feature.planimport.ui.source.hasCamera
import com.fernandocorreia.khepri.feature.planimport.ui.source.rememberPlanSourceLaunchers
import com.fernandocorreia.khepri.feature.planimport.ui.workout.workoutReview

/**
 * Import a plan: pick a file or photo, check what was read, save. The person never says what the file is. A swipe, a
 * tap outside and Back close it only while there is nothing to lose.
 */
@Composable
fun PlanImportScreen(viewModel: PlanImportViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var picking by rememberSaveable { mutableStateOf(false) }
    val launchers = rememberPlanSourceLaunchers(viewModel::onEvent)
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is PlanImportEffect.OpenCamera -> launchers.camera(effect.uri)
        }
    }
    HoldSheet(state.isHeld, onBack = { viewModel.onEvent(PlanReviewEvent.Back) })
    LaunchedEffect(state.busy) { if (state.busy != null) focus.clearFocus() }
    PlanImportContent(state, viewModel::onEvent, onChoose = { picking = true }, modifier)
    if (picking) {
        PlanSourceSheet(
            hasCamera = remember(context) { context.hasCamera() },
            onPick = {
                picking = false
                launchers.pick(it)
            },
            onDismiss = { picking = false },
        )
    }
    ImportDialogs(state, viewModel::onEvent)
}

@Composable
internal fun PlanImportContent(
    state: PlanImportUiState,
    onEvent: (PlanImportEvent) -> Unit,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = if (state.page is ImportPage.Meal) R.string.import_meal_plan else R.string.import_plan
    PlanReviewContent(state, onEvent, stringResource(title), "plan-import-sheet", modifier) { Start(onChoose) }
}

/** The plans under review, one at a time; [start] is what the sheet shows before there is any. */
@Composable
internal fun PlanReviewContent(
    state: PlanImportUiState,
    onEvent: (PlanReviewEvent) -> Unit,
    title: String,
    tag: String,
    modifier: Modifier = Modifier,
    start: @Composable () -> Unit,
) {
    Surface(
        modifier.fillMaxSize().testTag(tag),
        color = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
    ) {
        Box {
            // Under the progress card nothing answers, to touch or to TalkBack.
            Column(if (state.busy != null) Modifier.clearAndSetSemantics {} else Modifier) {
                ImportTopBar(title, state, onEvent)
                state.problem?.let { ProblemLine(it) }
                // A plan of its own list: the next one starts at its top.
                key(state.page::class) { Page(state, onEvent, start) }
            }
            state.busy?.let { ProgressCard(it) }
        }
    }
}

/** Out of the scroll, so a refused save is never off screen. */
@Composable
private fun ProblemLine(problem: ImportProblem) {
    IconLine(
        problem.text(),
        R.drawable.ic_error,
        KhepriTheme.colors.destructive,
        Modifier.padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm)
            .testTag("import-problem")
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun Page(state: PlanImportUiState, onEvent: (PlanReviewEvent) -> Unit, start: @Composable () -> Unit) {
    val meal =
        remember(onEvent) {
            MealReviewActions(
                onEdit = { onEvent(PlanReviewEvent.EditMeal(it)) },
                onNumberLeft = { onEvent(PlanReviewEvent.NumberLeft) },
            )
        }
    LazyColumn(
        Modifier.fillMaxSize().imePadding().testTag("import-list"),
        contentPadding =
            PaddingValues(
                start = KhepriTheme.spacing.lg,
                end = KhepriTheme.spacing.lg,
                top = KhepriTheme.spacing.sm,
                bottom = KhepriTheme.spacing.xxl,
            ),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
    ) {
        notes(state.notes)
        when (val page = state.page) {
            ImportPage.Start -> item { start() }
            is ImportPage.Workout -> workoutReview(page.draft) { onEvent(PlanReviewEvent.EditWorkout(it)) }
            is ImportPage.Meal -> mealReview(page.draft, meal)
        }
    }
}

private fun LazyListScope.notes(notes: List<ImportNote>) {
    items(notes) {
        IconLine(
            it.text(),
            R.drawable.ic_info,
            KhepriTheme.colors.foreground,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Start(onChoose: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        ProminentButton(
            stringResource(R.string.choose_file_or_photo),
            onClick = onChoose,
            modifier = Modifier.testTag("import-choose"),
        )
        Text(
            stringResource(R.string.a_workout_plan_a_meal_plan_or_both_in),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
        )
    }
}
