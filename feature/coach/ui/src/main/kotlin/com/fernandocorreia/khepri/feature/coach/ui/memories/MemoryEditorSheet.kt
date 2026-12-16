package com.fernandocorreia.khepri.feature.coach.ui.memories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.ui.hideFully
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description

/** iOS `MemoryForm`: the words and their kind. It slides away before it leaves, closed by state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MemoryEditorSheet(
    editor: MemoryEditor?,
    categories: List<String>,
    onEvent: (MemoriesEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    var last by remember { mutableStateOf<MemoryEditor?>(null) }
    LaunchedEffect(editor == null) { if (editor == null) sheetState.hideFully().also { last = null } }
    if (editor != null) last = editor
    val shown = editor ?: last ?: return
    val pane = stringResource(if (shown.id == null) R.string.add_memory else R.string.edit_memory)
    ModalBottomSheet(
        onDismissRequest = { onEvent(MemoriesEvent.CloseEditor) },
        modifier =
            modifier.semantics {
                testTagsAsResourceId = true
                paneTitle = pane
            },
        sheetState = sheetState,
        containerColor = KhepriTheme.colors.card,
        contentColor = KhepriTheme.colors.cardForeground,
    ) {
        EditorForm(shown, categories, onEvent)
    }
}

@Composable
private fun EditorForm(editor: MemoryEditor, categories: List<String>, onEvent: (MemoriesEvent) -> Unit) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onEvent(MemoriesEvent.CloseEditor) }, modifier = Modifier.testTag("memory-cancel")) {
                Text(stringResource(R.string.cancel))
            }
            Text(
                stringResource(if (editor.id == null) R.string.add_memory else R.string.edit_memory),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            TextButton(
                onClick = { onEvent(MemoriesEvent.Save) },
                enabled = editor.canSave,
                modifier = Modifier.testTag("memory-save"),
            ) {
                Text(stringResource(R.string.save), fontWeight = FontWeight.SemiBold)
            }
        }
        KhepriTextField(
            value = editor.content,
            onValueChange = { onEvent(MemoriesEvent.EditorChanged(editor.category, it)) },
            label = stringResource(R.string.what_should_your_coach_know),
            modifier = Modifier.testTag("memory-content"),
            error = editor.error?.let { fieldMessage(it) },
            singleLine = false,
            enabled = !editor.saving,
        )
        KindPicker(editor, categories, onEvent)
    }
}

/** The server names what it refused in a field; anything else is said as usual. */
@Composable
private fun fieldMessage(error: AppError): String =
    (error as? AppError.FieldValidation)?.let { it.fields["content"] ?: it.fields["category"] } ?: error.description()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KindPicker(editor: MemoryEditor, categories: List<String>, onEvent: (MemoriesEvent) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it && !editor.saving }) {
        OutlinedTextField(
            value = categoryLabel(editor.category),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.kind)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier =
                Modifier.fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .testTag("memory-kind"),
        )
        ExposedDropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.semantics { testTagsAsResourceId = true },
        ) {
            categories.forEach { category ->
                DropdownMenuItem(
                    text = { Text(categoryLabel(category)) },
                    onClick = {
                        open = false
                        onEvent(MemoriesEvent.EditorChanged(category, editor.content))
                    },
                    modifier = Modifier.testTag("memory-kind-$category"),
                )
            }
        }
    }
}
