package com.fernandocorreia.khepri.feature.planimport.ui.meal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealEdit
import com.fernandocorreia.khepri.feature.planimport.ui.components.Choice
import com.fernandocorreia.khepri.feature.planimport.ui.components.ChoiceField
import com.fernandocorreia.khepri.feature.planimport.ui.components.ChosenText
import com.fernandocorreia.khepri.feature.planimport.ui.components.Detail
import com.fernandocorreia.khepri.feature.planimport.ui.components.NumberField

/** The imported plan's name, mode and carb type, chosen as for a new plan. */
@Composable
internal fun MealSettings(draft: MealDraft, actions: MealReviewActions) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        KhepriTextField(
            value = draft.name,
            onValueChange = { actions.onEdit(MealEdit.Name(it)) },
            label = stringResource(R.string.plan_name),
            modifier = Modifier.testTag("import-plan-name"),
        )
        ModeField(draft, actions.onEdit)
        CarbTypeField(draft, actions.onEdit)
        if (draft.planType == MealDraft.CUSTOM) {
            NumberField(
                value = draft.customCarbPct,
                onChange = { actions.onEdit(MealEdit.CarbShare(it)) },
                onLeave = actions.onNumberLeft,
                label = stringResource(R.string.carbs_of_target),
                modifier = Modifier.testTag("import-carb-share"),
            )
        }
        Detail(
            stringResource(
                when {
                    draft.isEveryDay -> R.string.your_plan_names_no_days_so_it_is_saved
                    draft.isAdvanced -> R.string.advanced_pick_each_days_weekday_a_day
                    else -> R.string.easy_days_run_from_monday_in_order_and
                }
            )
        )
        if (!draft.hasTarget) {
            Detail(
                stringResource(R.string.you_have_no_macro_target_yet_work_it_out),
                Modifier.testTag("import-no-target"),
                KhepriTheme.colors.destructive,
            )
        }
    }
}

@Composable
private fun ModeField(draft: MealDraft, onEdit: (MealEdit) -> Unit) {
    val easy = stringResource(R.string.easy)
    val advanced = stringResource(R.string.advanced)
    ChoiceField(
        shown = ChosenText(stringResource(R.string.mode), if (draft.isAdvanced) advanced else easy),
        choices = listOf(Choice(MealDraft.EASY, easy, "easy"), Choice(MealDraft.ADVANCED, advanced, "advanced")),
        onChoose = { onEdit(MealEdit.Mode(it)) },
        tag = "import-mode",
    )
}

@Composable
private fun CarbTypeField(draft: MealDraft, onEdit: (MealEdit) -> Unit) {
    // A file has no custom share of its own, and an easy plan cannot take one.
    val types = MealDraft.CARB_TYPES + listOfNotNull(MealDraft.CUSTOM.takeIf { draft.isAdvanced })
    val choices = types.map { Choice(it, carbTypeName(it), it) }
    val chosen = choices.firstOrNull { it.value == draft.planType }
    ChoiceField(
        shown = ChosenText(stringResource(R.string.carb_type), chosen?.label ?: stringResource(R.string.choose)),
        choices = choices,
        onChoose = { onEdit(MealEdit.CarbType(it)) },
        tag = "import-carb-type",
    )
}

@Composable
private fun carbTypeName(type: String): String =
    stringResource(
        when (type) {
            "no_carb" -> R.string.no_carb
            "low_carb" -> R.string.low_carb
            "mid_carb" -> R.string.mid_carb
            "high_carb" -> R.string.high_carb
            else -> R.string.custom
        }
    )
