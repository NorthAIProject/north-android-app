package com.fernandocorreia.khepri.feature.nutrition.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description

/** Why the last thing asked for did not happen, over what is still on screen; [onRetry] when it can be asked again. */
@Composable
internal fun ErrorLine(error: AppError, tag: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        Text(
            error.description(),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.destructive,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag(tag),
        )
        if (onRetry != null) {
            TextButton(onClick = onRetry, modifier = Modifier.testTag("$tag-retry")) {
                Text(stringResource(R.string.try_again))
            }
        }
    }
}

/** What a failure shows: nothing for a call dropped by signing out. */
internal fun AppError.shown(): AppError? = takeUnless { it is AppError.SignedOut }

@Preview
@Composable
private fun ErrorLinePreview() {
    KhepriTheme { ErrorLine(AppError.Network(interrupted = false), "preview", onRetry = {}) }
}
