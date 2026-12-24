package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** A row of a [GroupedSection] holding controls of its own, so TalkBack reads each by itself. */
@Composable
public fun ControlRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .background(KhepriTheme.colors.surface)
            .padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm)
    ) {
        content()
    }
}

/** iOS `WaterAmountField`: any whole number of [unit]. */
@Composable
public fun AmountField(
    text: String,
    unit: String,
    onChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val label = "${stringResource(R.string.other_amount)} ($unit)"
    KhepriTextField(
        value = text,
        onValueChange = onChange,
        label = label,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = modifier.testTag(tag),
    )
}

/** Adds what was typed beside it, and puts the keyboard away. */
@Composable
public fun AddButton(
    label: String,
    onAdd: () -> Unit,
    enabled: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    TextButton(
        onClick = {
            focus.clearFocus()
            onAdd()
        },
        enabled = enabled,
        modifier = modifier.testTag(tag),
    ) {
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}

/** A [field] with its [button] at the end, or under it when large text needs the width. */
@Suppress("ContentSlotReused") // Only the button, which has no state to lose. The field stays where it is.
@Composable
public fun FieldAndButton(
    field: @Composable (Modifier) -> Unit,
    button: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isUnder = isLargeText()
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            field(Modifier.weight(1f))
            if (!isUnder) button()
        }
        if (isUnder) button()
    }
}

@Preview
@Composable
private fun AmountFieldPreview() {
    KhepriTheme {
        ControlRow {
            FieldAndButton(
                field = { AmountField("330", "ml", {}, "amount", it) },
                button = { AddButton("Add", {}, enabled = true, tag = "add") },
            )
        }
    }
}
