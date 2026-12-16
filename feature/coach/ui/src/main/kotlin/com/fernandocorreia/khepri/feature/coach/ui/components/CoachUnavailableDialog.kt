package com.fernandocorreia.khepri.feature.coach.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description

/** iOS's "Coach unavailable" alert: a conversation that could not be started or deleted, and why. */
@Composable
internal fun CoachUnavailableDialog(error: AppError, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
        modifier = modifier,
        title = { Text(stringResource(R.string.coach_unavailable)) },
        text = { Text(error.description()) },
        containerColor = KhepriTheme.colors.surface,
        titleContentColor = KhepriTheme.colors.foreground,
        textContentColor = KhepriTheme.colors.mutedForeground,
    )
}
