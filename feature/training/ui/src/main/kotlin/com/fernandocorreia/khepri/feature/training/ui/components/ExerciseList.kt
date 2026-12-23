package com.fernandocorreia.khepri.feature.training.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.TrailingAction
import com.fernandocorreia.khepri.core.designsystem.component.clearIcon
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing

/** Search the library, as you type. */
@Composable
internal fun SearchField(query: String, label: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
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
        modifier = modifier.padding(horizontal = KhepriTheme.spacing.lg).testTag("exercise-search"),
    )
}

/**
 * The exercises [listed], under [header] when it has one: a spinner while there are none yet, and why there are none in
 * [error].
 */
@Composable
internal fun ExerciseList(
    listed: List<ExerciseListing>?,
    art: Map<String, ExerciseArtwork>,
    error: AppError?,
    onRetry: () -> Unit,
    onWantArt: (String) -> Unit,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    header: String? = null,
) {
    Column(modifier) {
        error?.let { Problem(it, onRetry) }
        when {
            listed != null -> Listed(listed, art, header, onWantArt, onPick)
            error == null ->
                Box(Modifier.fillMaxWidth().padding(KhepriTheme.spacing.xxl), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.testTag("exercises-loading"), color = KhepriTheme.colors.signal)
                }
        }
    }
}

@Composable
private fun Listed(
    listed: List<ExerciseListing>,
    art: Map<String, ExerciseArtwork>,
    header: String?,
    onWantArt: (String) -> Unit,
    onPick: (String) -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = KhepriTheme.spacing.lg).testTag("exercise-list"),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        item(key = "header") {
            if (header == null) Box(Modifier.padding(top = 16.dp))
            else Eyebrow(header, Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp).semantics { heading() })
        }
        if (listed.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.nothing_matches_yet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                    modifier =
                        Modifier.padding(16.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag("exercises-empty"),
                )
            }
        }
        itemsIndexed(listed, key = { _, exercise -> exercise.slug }) { index, exercise ->
            ListingRow(
                exercise,
                art[exercise.slug],
                onWantArt = onWantArt,
                onClick = { onPick(exercise.slug) },
                modifier = Modifier.clip(cardShape(index, listed.lastIndex)).testTag("pick-${exercise.slug}"),
            )
        }
    }
}

/** Lazy rows drawn as one card: rounded where the card begins and ends. */
@Composable
private fun cardShape(index: Int, last: Int): RoundedCornerShape {
    val top = if (index == 0) KhepriTheme.radii.medium else 0.dp
    val bottom = if (index == last) KhepriTheme.radii.medium else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
private fun Problem(error: AppError, onRetry: () -> Unit) {
    if (error is AppError.SignedOut) return
    Column(
        Modifier.fillMaxWidth().padding(KhepriTheme.spacing.lg).testTag("exercises-error"),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
    ) {
        Text(
            error.description(),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.destructive,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.try_again)) }
    }
}
