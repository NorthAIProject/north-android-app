package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.TrailingAction
import com.fernandocorreia.khepri.core.designsystem.component.clearIcon
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** Searches as you type: Search on the keyboard only puts it away. [tag] is its test tag. */
@Composable
public fun SearchField(
    query: String,
    label: String,
    onQuery: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    KhepriTextField(
        value = query,
        onValueChange = onQuery,
        label = label,
        trailingAction =
            if (query.isEmpty()) null
            else TrailingAction(clearIcon(), stringResource(R.string.clear_text)) { onQuery("") },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        modifier = modifier.padding(horizontal = KhepriTheme.spacing.lg).testTag(tag),
    )
}
