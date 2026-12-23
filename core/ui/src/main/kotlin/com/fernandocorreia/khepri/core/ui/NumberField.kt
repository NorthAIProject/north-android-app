package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField

/**
 * A number that may be missing. While it has the cursor it shows what was typed ("12." on the way to "12.5"); otherwise
 * [value], which the server may change. [onLeave] is called as the cursor goes. [placeholder] says what it may be.
 */
@Composable
public fun NumberField(
    value: Double?,
    onChange: (Double?) -> Unit,
    onLeave: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
) {
    val locale = appLocale()
    var focused by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    KhepriTextField(
        value = if (focused) typed else numberText(value, locale),
        onValueChange = {
            if (isNumberText(it)) {
                val changed = typedNumber(it) != typedNumber(typed)
                typed = it
                if (changed) onChange(typedNumber(it))
            }
        },
        label = label,
        placeholder = placeholder,
        modifier =
            modifier.onFocusChanged {
                if (it.isFocused == focused) return@onFocusChanged
                if (it.isFocused) typed = numberText(value, locale) else onLeave()
                focused = it.isFocused
            },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
    )
}
