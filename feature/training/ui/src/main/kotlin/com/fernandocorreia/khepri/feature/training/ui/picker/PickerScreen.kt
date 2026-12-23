package com.fernandocorreia.khepri.feature.training.ui.picker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.TrailingAction
import com.fernandocorreia.khepri.core.designsystem.component.clearIcon
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing
import com.fernandocorreia.khepri.feature.training.ui.components.ListingRow
import com.fernandocorreia.khepri.feature.training.ui.components.SheetHeader

@Composable
fun PickerScreen(viewModel: PickerViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PickerContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun PickerContent(state: PickerUiState, onEvent: (PickerEvent) -> Unit, modifier: Modifier = Modifier) {
    val keyboard = LocalSoftwareKeyboardController.current
    Column(modifier.fillMaxSize().imePadding().testTag("exercise-picker")) {
        SheetHeader(
            stringResource(if (state.isSwap) R.string.swap_exercise else R.string.add_exercise),
            onCancel = { onEvent(PickerEvent.Cancel) },
        )
        KhepriTextField(
            value = state.query,
            onValueChange = { onEvent(PickerEvent.Search(it)) },
            label = stringResource(R.string.search_the_library),
            trailingAction =
                if (state.query.isEmpty()) null
                else {
                    TrailingAction(clearIcon(), stringResource(R.string.clear_text)) { onEvent(PickerEvent.Search("")) }
                },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg).testTag("exercise-search"),
        )
        state.error?.let { Problem(it) { onEvent(PickerEvent.Retry) } }
        val listed = state.listed
        when {
            listed != null -> Listed(state, listed, onEvent)
            state.error == null ->
                Box(Modifier.fillMaxWidth().padding(KhepriTheme.spacing.xxl), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.testTag("picker-loading"), color = KhepriTheme.colors.signal)
                }
        }
    }
}

@Composable
private fun Listed(state: PickerUiState, listed: List<ExerciseListing>, onEvent: (PickerEvent) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = KhepriTheme.spacing.lg).testTag("picker-list"),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        item(key = "header") {
            if (state.query.isBlank()) {
                Eyebrow(
                    stringResource(R.string.suggested),
                    Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
                )
            } else {
                Box(Modifier.padding(top = 16.dp))
            }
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
                            .testTag("picker-empty"),
                )
            }
        }
        itemsIndexed(listed, key = { _, exercise -> exercise.slug }) { index, exercise ->
            ListingRow(
                exercise,
                state.art[exercise.slug],
                onWantArt = { onEvent(PickerEvent.WantArt(it)) },
                onClick = { onEvent(PickerEvent.Pick(exercise.slug)) },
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
        Modifier.fillMaxWidth().padding(KhepriTheme.spacing.lg).testTag("picker-error"),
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

@Preview
@Composable
private fun PickerPreview() {
    val rows =
        listOf(
            ExerciseListing("push-up", "Push-Up", listOf("chest"), "none", hasArt = false),
            ExerciseListing("row", "Bent-Over Row", listOf("lats", "rhomboids"), "barbell", hasArt = false),
        )
    KhepriTheme { PickerContent(PickerUiState(suggested = rows), onEvent = {}) }
}
