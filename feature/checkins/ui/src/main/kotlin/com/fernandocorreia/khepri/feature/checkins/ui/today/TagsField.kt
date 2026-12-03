package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R

/** From this font scale the hint, as a floating label, would wrap inside the field's border. */
private const val LARGE_TEXT = 1.5f

/**
 * iOS's tags field, the form's last: the hint is a floating label, so it stays once the field is filled; at large text
 * it is a caption above the field instead. Done closes the keyboard.
 */
@Composable
internal fun TagsField(tags: String, onChange: (String) -> Unit, onFocus: () -> Unit) {
    val hint = stringResource(R.string.tags_separated_by_commas)
    val focus = LocalFocusManager.current
    val options =
        KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        )
    val actions = KeyboardActions(onDone = { focus.clearFocus() })
    val field = Modifier.testTag("check-in-tags").onFocusChanged { if (it.isFocused) onFocus() }
    if (LocalDensity.current.fontScale < LARGE_TEXT) {
        KhepriTextField(
            value = tags,
            onValueChange = onChange,
            label = hint,
            keyboardOptions = options,
            keyboardActions = actions,
            modifier = field,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            Text(
                hint,
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.padding(horizontal = KhepriTheme.spacing.xs).clearAndSetSemantics {},
            )
            OutlinedTextField(
                value = tags,
                onValueChange = onChange,
                singleLine = true,
                keyboardOptions = options,
                keyboardActions = actions,
                shape = RoundedCornerShape(KhepriTheme.radii.control),
                modifier = field.fillMaxWidth().semantics { contentDescription = hint },
            )
        }
    }
}
