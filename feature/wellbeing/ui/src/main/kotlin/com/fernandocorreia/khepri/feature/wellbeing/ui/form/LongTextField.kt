package com.fernandocorreia.khepri.feature.wellbeing.ui.form

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField

/** A field that starts with room for a few lines and grows as they are written (iOS `lineLimit(6...20)`). */
@Composable
internal fun LongTextField(
    text: String,
    label: String,
    onChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    KhepriTextField(
        value = text,
        onValueChange = onChange,
        label = label,
        singleLine = false,
        minLines = 6,
        maxLines = 20,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = modifier.testTag(tag),
    )
}
