package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** One of a [ChoiceField]'s options. [tag] ends its menu item's test tag. */
public data class Choice<T>(public val value: T, public val label: String, public val tag: String)

/** What a [ChoiceField] shows: [text] is the chosen option's label, or what asks for one; [wrong] marks it red. */
public data class ChosenText(
    public val label: String,
    public val text: String,
    public val wrong: Boolean = false,
    public val error: String? = null,
)

/** One choice from a menu, under its label. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
public fun <T> ChoiceField(
    shown: ChosenText,
    choices: List<Choice<T>>,
    onChoose: (T) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }, modifier = modifier) {
        OutlinedTextField(
            value = shown.text,
            onValueChange = {},
            readOnly = true,
            label = { Text(shown.label) },
            isError = shown.wrong,
            supportingText = shown.error?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            shape = RoundedCornerShape(KhepriTheme.radii.control),
            modifier =
                Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).testTag(tag),
        )
        ExposedDropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.semantics { testTagsAsResourceId = true },
        ) {
            choices.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(choice.label) },
                    onClick = {
                        open = false
                        onChoose(choice.value)
                    },
                    modifier = Modifier.testTag("$tag-${choice.tag}"),
                )
            }
        }
    }
}
