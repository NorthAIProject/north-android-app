package com.fernandocorreia.khepri.feature.nutrition.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.PageBody
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.QuestionDialog
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.carbTypeName
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbTypes
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanSummary
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ActionRow
import com.fernandocorreia.khepri.feature.nutrition.ui.components.ErrorLine
import com.fernandocorreia.khepri.feature.nutrition.ui.components.RowAction
import com.fernandocorreia.khepri.feature.nutrition.ui.components.dayCountText
import com.fernandocorreia.khepri.feature.nutrition.ui.components.title
import kotlinx.coroutines.cancel

@Composable
fun MealPlansPart(viewModel: MealPlansViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MealPlansContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun MealPlansContent(
    state: MealPlansUiState,
    onEvent: (MealPlansEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PageBody(state.page, onRefresh = { onEvent(MealPlansEvent.Refresh) }, tag = "meal-plans", modifier) { plans ->
        state.error?.let { ErrorLine(it, "meal-plans-error") }
        if (plans.isNotEmpty()) {
            GroupedSection {
                plans.forEach { plan -> key(plan.id) { PlanRow(plan, plan.id !in state.deleting, onEvent) } }
            }
        }
        GroupedSection {
            NavigationRow(
                stringResource(R.string.new_plan),
                onClick = { onEvent(MealPlansEvent.NewPlan) },
                icon = painterResource(R.drawable.ic_add),
                chevron = false,
                modifier = Modifier.testTag("new-meal-plan"),
            )
            NavigationRow(
                stringResource(R.string.import_plan),
                onClick = { onEvent(MealPlansEvent.ImportPlan) },
                icon = painterResource(R.drawable.ic_document),
                chevron = false,
                modifier = Modifier.testTag("import-meal-plan"),
            )
            NavigationRow(
                stringResource(R.string.build_with_ai),
                onClick = { onEvent(MealPlansEvent.BuildPlan) },
                icon = painterResource(R.drawable.ic_sparkles),
                chevron = false,
                modifier = Modifier.testTag("build-meal-plan"),
            )
        }
    }
    state.asking?.let { DeleteQuestion(it, onEvent) }
}

@Composable
private fun PlanRow(plan: MealPlanSummary, enabled: Boolean, onEvent: (MealPlansEvent) -> Unit) {
    ActionRow(
        plan.name,
        listOf(
            RowAction(
                stringResource(R.string.delete),
                R.drawable.ic_delete,
                "delete-meal-plan",
                destructive = true,
                onPick = { onEvent(MealPlansEvent.AskDelete(plan)) },
            )
        ),
        tag = "meal-plan-${plan.id}",
        enabled = enabled,
        onClick = { onEvent(MealPlansEvent.Open(plan)) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(plan.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                listOf(carbTypeName(plan.carbType), dayCountText(plan.dayCount), plan.mode.title()).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
    }
}

/** iOS deletes at once. A plan can hold weeks of work and a swipe is easily made, so here it asks. */
@Composable
private fun DeleteQuestion(plan: MealPlanSummary, onEvent: (MealPlansEvent) -> Unit) {
    QuestionDialog(
        title = stringResource(R.string.nutrition_delete_plan_title, plan.name),
        text = stringResource(R.string.nutrition_delete_plan_body),
        onDismiss = { onEvent(MealPlansEvent.Keep) },
        confirm = {
            DialogAnswer(
                stringResource(R.string.delete),
                "confirm-delete-meal-plan",
                destructive = true,
                onClick = { onEvent(MealPlansEvent.Delete) },
            )
        },
        dismiss = {
            DialogAnswer(
                stringResource(R.string.cancel),
                "keep-meal-plan",
                onClick = { onEvent(MealPlansEvent.Keep) },
            )
        },
    )
}

@Preview
@Composable
private fun MealPlansPreview() {
    KhepriTheme { MealPlansContent(MealPlansUiState(PageState(Loadable.Content(previewPlans))), onEvent = {}) }
}

internal val previewPlans =
    listOf(
        MealPlanSummary("weeks", "Training weeks", CarbTypes.MID, PlanMode.Easy, dayCount = 7),
        MealPlanSummary("race", "Race week", CarbTypes.CUSTOM, PlanMode.Advanced, dayCount = 1),
    )
