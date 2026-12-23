package com.fernandocorreia.khepri.feature.nutrition.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError

/** A sheet whose plan is still being read, or could not be: [error]. */
@Composable
internal fun Unread(error: AppError?, tag: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    if (error == null) Waiting(modifier) else ErrorLine(error, tag, modifier, onRetry)
}

@Preview
@Composable
private fun UnreadPreview() {
    KhepriTheme { Unread(AppError.InvalidResponse, "preview", onRetry = {}) }
}
