package com.fernandocorreia.khepri.core.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/**
 * A question that stops the page, with [text] under it when there is more to say: [confirm] and [dismiss] hold a
 * [DialogAnswer] each, or nothing.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
public fun QuestionDialog(
    title: String,
    text: String?,
    onDismiss: () -> Unit,
    confirm: @Composable () -> Unit,
    dismiss: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = confirm,
        dismissButton = dismiss,
        // A dialog is its own window: the activity's resource-id switch does not reach it.
        modifier = modifier.semantics { testTagsAsResourceId = true },
        title = { Text(title) },
        text = text?.let { { Text(it) } },
        containerColor = KhepriTheme.colors.surface,
        titleContentColor = KhepriTheme.colors.foreground,
        textContentColor = KhepriTheme.colors.mutedForeground,
    )
}

/** One answer of a [QuestionDialog]; [destructive] for one that throws something away. */
@Composable
public fun DialogAnswer(
    text: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    TextButton(onClick = onClick, modifier = modifier.testTag(tag)) {
        Text(text, color = if (destructive) KhepriTheme.colors.destructive else KhepriTheme.colors.signal)
    }
}
