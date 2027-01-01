package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

private const val MAX_LINES = 6

/**
 * What a chat is written in, one to six lines. Text put there by anything but the keyboard (a draft, a message to edit)
 * is written on from its end. What is typed is cut by [capped] when it is too long.
 */
@Composable
public fun MessageField(
    text: String,
    onText: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    capped: (String) -> String = { it },
) {
    var field by remember { mutableStateOf(text.atItsEnd()) }
    var told by remember { mutableStateOf(text) }
    if (text != told) {
        told = text
        if (text != field.text) field = text.atItsEnd()
    }
    val style = MaterialTheme.typography.bodyLarge.copy(color = KhepriTheme.colors.foreground)
    BasicTextField(
        value = field,
        onValueChange = {
            val kept = capped(it.text)
            field = if (kept == it.text) it else kept.atItsEnd()
            onText(kept)
        },
        textStyle = style,
        maxLines = MAX_LINES,
        cursorBrush = SolidColor(KhepriTheme.colors.signal),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        // The placeholder names the field only while it is empty; TalkBack always hears it.
        modifier = modifier.semantics { contentDescription = placeholder }.testTag("composer"),
        decorationBox = { inner ->
            Box(
                Modifier.background(KhepriTheme.colors.muted, RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (field.text.isEmpty()) {
                    Text(placeholder, style = style.copy(color = KhepriTheme.colors.mutedForeground))
                }
                inner()
            }
        },
    )
}

private fun String.atItsEnd() = TextFieldValue(this, TextRange(length))

/** Sends what a [MessageField] holds. */
@Composable
public fun SendButton(enabled: Boolean, onSend: () -> Unit, modifier: Modifier = Modifier) {
    FilledIconButton(
        onClick = onSend,
        enabled = enabled,
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = KhepriTheme.colors.signal,
                contentColor = KhepriTheme.colors.primaryForeground,
            ),
        modifier = modifier.testTag("send"),
    ) {
        Icon(painterResource(R.drawable.ic_arrow_up), contentDescription = stringResource(R.string.send))
    }
}

@Preview
@Composable
private fun MessageFieldPreview() {
    KhepriTheme {
        Column {
            MessageField("", onText = {}, placeholder = stringResource(R.string.message_your_coach))
            SendButton(enabled = true, onSend = {})
        }
    }
}
