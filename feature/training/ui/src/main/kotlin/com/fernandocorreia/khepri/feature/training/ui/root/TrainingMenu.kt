package com.fernandocorreia.khepri.feature.training.ui.root

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummary
import com.fernandocorreia.khepri.feature.training.ui.R as TrainingR

private enum class OpenMenu {
    None,
    Options,
    Plans,
}

/** Training Options. Follow Another Plan opens the plans in the same place, as iOS's nested menu does. */
@Composable
internal fun TrainingMenu(
    otherPlans: List<PlanSummary>,
    onEvent: (TrainingEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(OpenMenu.None) }
    val pick = { event: TrainingEvent ->
        open = OpenMenu.None
        onEvent(event)
    }
    Box(modifier) {
        IconButton(onClick = { open = OpenMenu.Options }, modifier = Modifier.testTag("training-options")) {
            Icon(painterResource(TrainingR.drawable.ic_more), stringResource(R.string.training_options))
        }
        DropdownMenu(
            expanded = open != OpenMenu.None,
            onDismissRequest = { open = OpenMenu.None },
            // Its own window: Maestro finds the items by id only with this.
            modifier = Modifier.semantics { testTagsAsResourceId = true },
        ) {
            if (open == OpenMenu.Plans) {
                Item(R.string.follow_another_plan, R.drawable.ic_arrow_back, "menu-back") { open = OpenMenu.Options }
                otherPlans.forEachIndexed { index, plan ->
                    DropdownMenuItem(
                        text = { Text(plan.name) },
                        onClick = { pick(TrainingEvent.Follow(plan.id)) },
                        modifier = Modifier.testTag("follow-plan-$index"),
                    )
                }
            } else {
                Item(R.string.exercise_library, TrainingR.drawable.ic_list, "menu-library") {
                    pick(TrainingEvent.OpenLibrary)
                }
                Item(R.string.muscles_this_week, TrainingR.drawable.ic_body_goal, "menu-muscles") {
                    pick(TrainingEvent.OpenMuscles)
                }
                Item(R.string.activity_history, TrainingR.drawable.ic_activity, "menu-history") {
                    pick(TrainingEvent.OpenHistory)
                }
                if (otherPlans.isNotEmpty()) {
                    Item(R.string.follow_another_plan, TrainingR.drawable.ic_sync, "menu-follow", nested = true) {
                        open = OpenMenu.Plans
                    }
                }
                Item(R.string.new_plan, R.drawable.ic_add, "menu-new-plan") { pick(TrainingEvent.NewPlan) }
                Item(R.string.import_plan, TrainingR.drawable.ic_document, "menu-import") {
                    pick(TrainingEvent.ImportPlan)
                }
            }
        }
    }
}

@Composable
private fun Item(label: Int, @DrawableRes icon: Int, tag: String, nested: Boolean = false, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label), style = MaterialTheme.typography.bodyLarge) },
        onClick = onClick,
        leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
        trailingIcon =
            if (nested) {
                { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) }
            } else null,
        modifier = Modifier.testTag(tag),
    )
}
