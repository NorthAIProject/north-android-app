package com.fernandocorreia.khepri.feature.planimport.ui.meal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealEdit
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanMacros
import com.fernandocorreia.khepri.feature.planimport.ui.components.Choice
import com.fernandocorreia.khepri.feature.planimport.ui.components.ChoiceField
import com.fernandocorreia.khepri.feature.planimport.ui.components.ChosenText
import com.fernandocorreia.khepri.feature.planimport.ui.components.Detail
import com.fernandocorreia.khepri.feature.planimport.ui.components.Heading
import com.fernandocorreia.khepri.feature.planimport.ui.components.NotImported
import com.fernandocorreia.khepri.feature.planimport.ui.components.PlanAdvice
import com.fernandocorreia.khepri.feature.planimport.ui.components.RemoveDayButton
import com.fernandocorreia.khepri.feature.planimport.ui.components.weekdayName
import kotlin.math.roundToInt

/** iOS `MealImportReview`: the draft's settings, then each day's totals and meals. */
internal fun LazyListScope.mealReview(draft: MealDraft, actions: MealReviewActions) {
    item(key = "settings") { MealSettings(draft, actions) }
    draft.days.forEachIndexed { index, day ->
        item(key = day.id) { DayHeader(draft, day, index, actions.onEdit) }
        items(day.meals, key = { it.id }) { MealCard(it, actions) }
        if (draft.canRemoveDay) {
            item(key = "remove-${day.id}") {
                RemoveDayButton({ actions.onEdit(MealEdit.RemoveDay(day.id)) }, "import-remove-day-$index")
            }
        }
    }
    draft.advice?.let { item(key = "advice") { PlanAdvice(it) } }
    if (draft.unparsed.isNotEmpty()) {
        item(key = "unparsed") {
            NotImported(draft.unparsed, stringResource(R.string.these_lines_looked_like_part_of_the_plan_2))
        }
    }
}

@Composable
private fun DayHeader(draft: MealDraft, day: MealDraft.Day, index: Int, onEdit: (MealEdit) -> Unit) {
    val locale = appLocale()
    val label = day.label.ifEmpty { stringResource(R.string.day_2) }
    val weekday = day.weekday?.let { weekdayName(it, locale) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading(
            when {
                draft.isEveryDay -> stringResource(R.string.every_day)
                draft.isAdvanced || weekday == null -> label
                else -> stringResource(R.string.x_x_2, label, weekday)
            }
        )
        // A plan eaten every day has one day and no weekday to choose.
        if (draft.isAdvanced && !draft.isEveryDay) {
            ChoiceField(
                shown =
                    ChosenText(
                        label = stringResource(R.string.day_of_the_week),
                        text = weekday ?: stringResource(R.string.choose),
                        wrong = weekday == null,
                    ),
                choices = MealDraft.MONDAY_FIRST.map { Choice(it, weekdayName(it, locale), "$it") },
                onChoose = { onEdit(MealEdit.Weekday(day.id, it)) },
                tag = "import-weekday-$index",
            )
        }
        DayTotals(day, Modifier.testTag("import-totals-$index"))
    }
}

/** What the day adds up to, its target and what is left, and any macro it goes over. */
@Composable
private fun DayTotals(day: MealDraft.Day, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        day.totals?.let { Detail(stringResource(R.string.total_x, it.summary())) }
        val target = day.target
        val left = day.remaining
        if (target != null && left != null) {
            Detail(stringResource(R.string.target_x_left_x, target.summary(), left.summary()))
        }
        day.over?.forEach { Detail(it, color = KhepriTheme.colors.destructive) }
    }
}

/** "30 P · 54 C · 6 F", rounded to whole grams. */
@Composable
internal fun PlanMacros.summary(): String =
    stringResource(R.string.x_p_x_c_x_f, proteinG.roundToInt(), carbG.roundToInt(), fatG.roundToInt())
