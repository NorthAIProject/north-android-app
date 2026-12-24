package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.note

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
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.wellbeing.ui.form.FormSheet
import com.fernandocorreia.khepri.feature.wellbeing.ui.form.LongTextField

@Composable
fun NoteScreen(viewModel: NoteViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.saving)
    NoteContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun NoteContent(state: NoteUiState, onEvent: (NoteEvent) -> Unit, modifier: Modifier = Modifier) {
    FormSheet(
        stringResource(R.string.new_note),
        state.save,
        onSave = { onEvent(NoteEvent.Save) },
        onCancel = { onEvent(NoteEvent.Cancel) },
        tag = "note-sheet",
        modifier = modifier,
    ) {
        KhepriTextField(
            value = state.title,
            onValueChange = { onEvent(NoteEvent.Title(it)) },
            label = stringResource(R.string.title),
            enabled = !state.saving,
            keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            modifier = Modifier.testTag("note-title"),
        )
        LongTextField(
            state.text,
            stringResource(R.string.write_it_down),
            { onEvent(NoteEvent.Text(it)) },
            "note-text",
            enabled = !state.saving,
        )
    }
}

@Preview
@Composable
private fun NotePreview() {
    KhepriTheme { NoteContent(NoteUiState("What hurts", "The left knee, on stairs."), onEvent = {}) }
}
