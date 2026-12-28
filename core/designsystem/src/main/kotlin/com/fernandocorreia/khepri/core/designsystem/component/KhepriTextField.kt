package com.fernandocorreia.khepri.core.designsystem.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.R
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/**
 * The standard text field. A trailing action gets a 48 dp touch target. A field that is not [singleLine] grows from
 * [minLines] to [maxLines], then scrolls. The [label] wraps in an empty field, and is one line once it sits on the
 * edge. [placeholder] shows while it is empty and focused, and [prefix] before what is typed. A field too narrow for an
 * [error] is only marked [isWrong].
 */
@Composable
public fun KhepriTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    trailingAction: TrailingAction? = null,
    error: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    enabled: Boolean = true,
    placeholder: String? = null,
    prefix: String? = null,
    isWrong: Boolean = error != null,
) {
    val touches = remember { MutableInteractionSource() }
    val isLabelOnEdge = touches.collectIsFocusedAsState().value || value.isNotEmpty()
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = {
            Text(
                label,
                maxLines = if (isLabelOnEdge) 1 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
        },
        interactionSource = touches,
        placeholder = placeholder?.let { { Text(it) } },
        prefix = prefix?.let { { Text(it) } },
        trailingIcon =
            trailingAction?.let { action ->
                {
                    IconButton(onClick = action.onClick) {
                        Icon(action.icon, contentDescription = action.contentDescription)
                    }
                }
            },
        isError = isWrong,
        supportingText = error?.let { message -> { Text(message) } },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        enabled = enabled,
        shape = RoundedCornerShape(KhepriTheme.radii.control),
    )
}

/** The clear icon for a [TrailingAction]. */
@Composable public fun clearIcon(): Painter = painterResource(R.drawable.ic_clear)

@Preview
@Composable
private fun KhepriTextFieldPreview() {
    KhepriTheme {
        KhepriTextField(
            value = "Preview",
            onValueChange = {},
            label = "Label",
            trailingAction = TrailingAction(clearIcon(), "Clear", onClick = {}),
        )
    }
}
