package com.fernandocorreia.khepri.feature.settings.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.settings.domain.repository.UNKNOWN_VALUE

/**
 * A settings page over one [Editable] card (iOS `Loaded` with `saveToolbar`): a spinner until it loads, "Could not
 * load" with the reason and Try Again if it never does, then [content]. With [onSave], Save shows in the top bar while
 * [canSave] (a spinner while saving); without it the page saves as it changes. The last error shows under the content.
 */
@Composable
internal fun <T> EditablePage(
    title: String,
    editable: Editable<T>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    onSave: (() -> Unit)? = null,
    canSave: Boolean = editable.hasChanges,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    Scaffold(
        modifier = modifier.fillMaxSize().testTag(tag),
        containerColor = KhepriTheme.colors.background,
        topBar = {
            SectionTopBar(title, onBack = onBack) {
                if (onSave != null) SaveAction(editable.saving, canSave, onSave)
            }
        },
    ) { padding ->
        val value = editable.value
        val error = editable.error
        when {
            value != null ->
                Column(
                    Modifier.fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = KhepriTheme.spacing.lg)
                        .padding(top = KhepriTheme.spacing.sm, bottom = KhepriTheme.spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
                ) {
                    content(value)
                    if (error != null) ErrorRow(error)
                }
            // A load dropped by sign-out: the app is leaving this screen.
            error is AppError.SignedOut -> Unit
            error != null ->
                ErrorState(
                    error,
                    onRetry = onRetry,
                    modifier = Modifier.padding(padding).testTag("$tag-failed"),
                    title = stringResource(R.string.could_not_load),
                )
            else ->
                Box(Modifier.fillMaxSize().padding(padding).testTag("$tag-loading"), Alignment.Center) {
                    CircularProgressIndicator(color = KhepriTheme.colors.signal)
                }
        }
    }
}

@Composable
private fun SaveAction(saving: Boolean, canSave: Boolean, onSave: () -> Unit) {
    when {
        saving ->
            CircularProgressIndicator(
                color = KhepriTheme.colors.signal,
                strokeWidth = 2.dp,
                modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg).size(20.dp),
            )
        canSave ->
            TextButton(onClick = onSave, modifier = Modifier.testTag("settings-save")) {
                Text(stringResource(R.string.save), color = KhepriTheme.colors.signal)
            }
    }
}

/** iOS `ErrorRow`: the reason a load or save failed, in red, announced as it appears. */
@Composable
internal fun ErrorRow(error: AppError, modifier: Modifier = Modifier) {
    if (error is AppError.SignedOut) return
    GroupedSection(modifier.testTag("settings-error")) {
        GroupedRow(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            Icon(
                painterResource(R.drawable.ic_error),
                contentDescription = null,
                tint = KhepriTheme.colors.destructive,
                modifier = Modifier.size(20.dp),
            )
            Text(
                error.settingsText(),
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.destructive,
            )
        }
    }
}

/**
 * [description], except for a card holding a value this build does not know: the repository sends nothing and names the
 * field. Only the tone can be fixed elsewhere (Coaching Style); the rest are picked on their own page.
 */
@Composable
private fun AppError.settingsText(): String =
    when {
        this !is AppError.FieldValidation || message != UNKNOWN_VALUE -> description()
        fields[TONE_FIELD] == UNKNOWN_VALUE -> stringResource(R.string.choose_a_tone_in_coaching_style_first)
        else -> stringResource(R.string.error_generic_body)
    }

private const val TONE_FIELD = "coachingTone"
