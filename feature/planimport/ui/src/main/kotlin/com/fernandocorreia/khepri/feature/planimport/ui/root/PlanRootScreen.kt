package com.fernandocorreia.khepri.feature.planimport.ui.root

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.navigation.ui.FloatClearance
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.feature.planimport.domain.SavedPlans
import com.fernandocorreia.khepri.feature.planimport.ui.R as ImportR
import com.fernandocorreia.khepri.feature.planimport.ui.components.IconLine

/**
 * Stands in for the Nutrition section until its lane draws it: import a plan, and the word that it was saved. Delete
 * this package and its line in `PlanImportEntries` then.
 */
@Composable
internal fun PlanRootScreen(viewModel: PlanRootViewModel, modifier: Modifier = Modifier) {
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    PlanRootContent(
        saved = saved.filter { it.kind == PlanKind.Meal || it.from == PlanKind.Meal },
        onImport = viewModel::import,
        onBack = viewModel::back,
        modifier = modifier,
    )
}

@Composable
internal fun PlanRootContent(
    saved: List<SavedPlans.Plan>,
    onImport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.testTag("nutrition-root"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = { SectionTopBar(stringResource(R.string.nutrition), onBack) },
    ) { padding ->
        Column(
            Modifier.padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KhepriTheme.spacing.lg)
                .padding(top = KhepriTheme.spacing.sm, bottom = FloatClearance),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            Text(
                stringResource(R.string.plan_import_nutrition_body),
                style = MaterialTheme.typography.bodyLarge,
                color = KhepriTheme.colors.mutedForeground,
            )
            ProminentButton(
                stringResource(R.string.import_a_plan),
                onClick = onImport,
                modifier = Modifier.testTag("import-a-plan"),
            )
            saved.forEach { SavedLine(it) }
        }
    }
}

@Composable
private fun SavedLine(plan: SavedPlans.Plan) {
    IconLine(
        when {
            plan.name.isEmpty() -> stringResource(R.string.plan_import_saved_unnamed)
            plan.kind == PlanKind.Workout -> stringResource(R.string.plan_import_saved_workout, plan.name)
            else -> stringResource(R.string.plan_import_saved_meal, plan.name)
        },
        ImportR.drawable.ic_check,
        KhepriTheme.colors.foreground,
        Modifier.testTag("plan-saved").semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Preview
@Composable
private fun PlanRootPreview() {
    KhepriTheme {
        PlanRootContent(
            listOf(SavedPlans.Plan(PlanKind.Meal, "Autumn cut", PlanKind.Meal)),
            onImport = {},
            onBack = {},
        )
    }
}
