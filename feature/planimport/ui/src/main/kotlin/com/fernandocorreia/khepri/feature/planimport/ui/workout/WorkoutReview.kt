package com.fernandocorreia.khepri.feature.planimport.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutEdit
import com.fernandocorreia.khepri.feature.planimport.ui.components.Choice
import com.fernandocorreia.khepri.feature.planimport.ui.components.ChoiceField
import com.fernandocorreia.khepri.feature.planimport.ui.components.ChosenText
import com.fernandocorreia.khepri.feature.planimport.ui.components.Detail
import com.fernandocorreia.khepri.feature.planimport.ui.components.Heading
import com.fernandocorreia.khepri.feature.planimport.ui.components.NotImported
import com.fernandocorreia.khepri.feature.planimport.ui.components.RemoveDayButton
import com.fernandocorreia.khepri.feature.planimport.ui.components.weekdayName

/** iOS `WorkoutImportReview`: the draft as editable rows, blank where the file was silent. */
internal fun LazyListScope.workoutReview(draft: WorkoutDraft, onEdit: (WorkoutEdit) -> Unit) {
    item(key = "plan") { PlanName(draft, onEdit) }
    draft.days.forEachIndexed { index, day ->
        item(key = day.id) { DayHeader(day, index, day.weekday in draft.repeatedWeekdays, onEdit) }
        items(day.exercises, key = { it.id }) { ExerciseCard(it, onEdit) }
        item(key = "remove-${day.id}") {
            RemoveDayButton({ onEdit(WorkoutEdit.RemoveDay(day.id)) }, "import-remove-day-$index")
        }
    }
    if (draft.unparsed.isNotEmpty()) {
        item(key = "unparsed") {
            NotImported(draft.unparsed, stringResource(R.string.these_lines_looked_like_part_of_the_plan))
        }
    }
}

@Composable
private fun PlanName(draft: WorkoutDraft, onEdit: (WorkoutEdit) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        KhepriTextField(
            value = draft.name,
            onValueChange = { onEdit(WorkoutEdit.Name(it)) },
            label = stringResource(R.string.plan_name),
            modifier = Modifier.testTag("import-plan-name"),
        )
        Detail(stringResource(R.string.this_is_what_was_read_from_your_file))
        if (draft.hasMissingSets) Detail(stringResource(R.string.exercises_without_a_set_count_are_done))
    }
}

@Composable
private fun DayHeader(day: WorkoutDraft.Day, index: Int, repeated: Boolean, onEdit: (WorkoutEdit) -> Unit) {
    val locale = appLocale()
    val chosen = WorkoutDraft.WEEKDAYS.indexOf(day.weekday)
    // The English name is what the server takes; only the label is in the reader's language.
    val names = WorkoutDraft.WEEKDAYS.mapIndexed { place, name -> name to weekdayName(place + 1, locale) }
    val name = names.getOrNull(chosen)?.second ?: day.weekday
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading(day.label.ifEmpty { stringResource(R.string.training_day) })
        ChoiceField(
            shown =
                ChosenText(
                    label = stringResource(R.string.day_of_the_week),
                    text = name.ifEmpty { stringResource(R.string.choose) },
                    wrong = day.weekday.isEmpty() || repeated,
                    error =
                        if (repeated) stringResource(R.string.another_day_is_also_on_x_give_each_day, name) else null,
                ),
            choices = names.map { (value, label) -> Choice(value, label, value.lowercase()) },
            onChoose = { onEdit(WorkoutEdit.Weekday(day.id, it)) },
            tag = "import-weekday-$index",
        )
    }
}
