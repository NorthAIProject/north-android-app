package com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets

import androidx.annotation.StringRes
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.HabitArea
import com.fernandocorreia.khepri.feature.wellbeing.ui.form.FormSheet

@Composable
fun HabitScreen(viewModel: HabitViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    HabitContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun HabitContent(state: HabitUiState, onEvent: (HabitEvent) -> Unit, modifier: Modifier = Modifier) {
    FormSheet(
        stringResource(R.string.new_habit),
        state.save,
        onSave = { onEvent(HabitEvent.Save) },
        onCancel = { onEvent(HabitEvent.Cancel) },
        tag = "habit-sheet",
        modifier = modifier,
    ) {
        NameField(state.name, R.string.e_g_stretch_10_minutes, { onEvent(HabitEvent.Name(it)) }, "habit-name")
        GroupedSection {
            MenuRow(
                stringResource(R.string.area),
                stringResource(state.area.label),
                HabitArea.entries.map { it to stringResource(it.label) },
                state.area,
                state.choosingArea,
                onOpen = { onEvent(HabitEvent.AreaMenu(open = true)) },
                onDismiss = { onEvent(HabitEvent.AreaMenu(open = false)) },
                onPick = { onEvent(HabitEvent.Area(it)) },
                tag = "habit-area",
            )
        }
        DaysSection(state.days, { onEvent(HabitEvent.Day(it)) })
    }
}

/** What a habit or a reminder is called, with an [example] of one. */
@Composable
internal fun NameField(
    name: String,
    @StringRes example: Int,
    onChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    KhepriTextField(
        value = name,
        onValueChange = onChange,
        label = stringResource(R.string.name),
        placeholder = stringResource(example),
        keyboardOptions =
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        modifier = modifier.testTag(tag),
    )
}

@get:StringRes
private val HabitArea.label: Int
    get() =
        when (this) {
            HabitArea.Fitness -> R.string.fitness
            HabitArea.Health -> R.string.health
            HabitArea.Work -> R.string.work
            HabitArea.Learning -> R.string.learning
            HabitArea.Personal -> R.string.personal
            HabitArea.Other -> R.string.other
        }

@Preview
@Composable
private fun HabitPreview() {
    KhepriTheme { HabitContent(HabitUiState("Stretch 10 minutes"), onEvent = {}) }
}
