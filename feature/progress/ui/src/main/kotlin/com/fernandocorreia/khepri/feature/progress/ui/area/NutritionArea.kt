package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.EatingHabits
import com.fernandocorreia.khepri.feature.progress.domain.model.NutritionPage
import com.fernandocorreia.khepri.feature.progress.ui.components.Figure
import com.fernandocorreia.khepri.feature.progress.ui.components.FigureGrid
import com.fernandocorreia.khepri.feature.progress.ui.components.MeterRow
import com.fernandocorreia.khepri.feature.progress.ui.components.NO_VALUE
import com.fernandocorreia.khepri.feature.progress.ui.components.SegmentSection
import com.fernandocorreia.khepri.feature.progress.ui.components.SeriesSection
import com.fernandocorreia.khepri.feature.progress.ui.components.ValueRow
import com.fernandocorreia.khepri.feature.progress.ui.components.daysText
import com.fernandocorreia.khepri.feature.progress.ui.components.kcalText
import com.fernandocorreia.khepri.feature.progress.ui.components.shareText
import com.fernandocorreia.khepri.feature.progress.ui.insights.Highlights
import kotlin.math.roundToInt

@Composable
internal fun NutritionArea(page: NutritionPage, eating: EatingHabits?) {
    val goal = page.goal
    GroupedSection(
        footer =
            if (goal == null) stringResource(R.string.a_day_on_average_set_a_goal_in_settings)
            else stringResource(R.string.a_day_on_average_your_goal_is_x_and_x, goal.calories, goal.protein)
    ) {
        FigureGrid(
            listOf(
                Figure(stringResource(R.string.calories), page.avgCalories ?: NO_VALUE),
                Figure(stringResource(R.string.protein_2), page.avgProtein ?: NO_VALUE),
                Figure(stringResource(R.string.days_2), page.daysLogged.toString()),
                Figure(stringResource(R.string.entries), page.entries.toString()),
            )
        )
    }
    SeriesSection(stringResource(R.string.calories), page.calories, color = KhepriTheme.colors.dayFood)
    SegmentSection(stringResource(R.string.macros_g), page.macros)
    Highlights(page.highlights)
    if (eating != null && eating.daysLogged > 0) EatingSections(eating)
}

/** How somebody eats. It loads beside the page, which stands without it. */
@Composable
private fun EatingSections(eating: EatingHabits) {
    GroupedSection(Modifier.testTag("area-eating"), header = stringResource(R.string.how_you_eat)) {
        FigureGrid(eatingFigures(eating))
    }
    GroupedSection(header = stringResource(R.string.when_the_calories_land)) {
        eating.slots.forEach { slot ->
            MeterRow(slotName(slot.key), shareText(slot.share), slot.share, color = KhepriTheme.colors.dayFood)
        }
    }
    if (eating.topFoods.isNotEmpty()) {
        GroupedSection(header = stringResource(R.string.most_logged)) {
            eating.topFoods.forEach { food ->
                ValueRow(food.label, stringResource(R.string.x_x_kcal, food.count, food.kcal.roundToInt()))
            }
        }
    }
    val weekday = eating.weekdayKcal
    val weekend = eating.weekendKcal
    if (weekday != null && weekend != null) {
        GroupedSection(header = stringResource(R.string.weekdays_and_weekends)) {
            ValueRow(stringResource(R.string.weekdays), kcalText(weekday))
            ValueRow(stringResource(R.string.weekends), kcalText(weekend))
        }
    }
}

@Composable
private fun eatingFigures(eating: EatingHabits): List<Figure> =
    listOfNotNull(
        eating.goalKcal?.let {
            Figure(
                stringResource(R.string.on_target),
                stringResource(R.string.x_x_9, eating.onTargetDays, eating.daysLogged),
                stringResource(R.string.within_10_x_of_x_kcal, it.roundToInt()),
            )
        },
        eating.goalProteinG?.let {
            Figure(
                stringResource(R.string.protein_met),
                stringResource(R.string.x_x_9, eating.proteinDays, eating.daysLogged),
                stringResource(R.string.goal_x_g, it.roundToInt()),
            )
        },
        eating.proteinPerKg?.let {
            Figure(
                stringResource(R.string.protein_per_kg),
                stringResource(R.string.x_x_4, oneDecimal(it), stringResource(R.string.g)),
            )
        },
        Figure(
            stringResource(R.string.late_eating),
            daysText(eating.lateDays),
            stringResource(R.string.after_your_kitchen_closes),
        ),
    )

/** A part of the day this build does not know keeps the server's name for it. */
@Composable
private fun slotName(key: String): String =
    when (key) {
        "morning" -> stringResource(R.string.morning_before_11)
        "midday" -> stringResource(R.string.midday_1115)
        "afternoon" -> stringResource(R.string.afternoon_1518)
        "evening" -> stringResource(R.string.evening_1821)
        "late" -> stringResource(R.string.late_after_21)
        else -> key
    }
