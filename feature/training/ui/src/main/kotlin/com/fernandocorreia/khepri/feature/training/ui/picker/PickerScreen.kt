package com.fernandocorreia.khepri.feature.training.ui.picker

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SearchField
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing
import com.fernandocorreia.khepri.feature.training.ui.components.ExerciseList

@Composable
fun PickerScreen(viewModel: PickerViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PickerContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun PickerContent(state: PickerUiState, onEvent: (PickerEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().imePadding().testTag("exercise-picker")) {
        SheetHeader(
            stringResource(if (state.isSwap) R.string.swap_exercise else R.string.add_exercise),
            onCancel = { onEvent(PickerEvent.Cancel) },
        )
        SearchField(
            state.query,
            stringResource(R.string.search_the_library),
            { onEvent(PickerEvent.Search(it)) },
            "exercise-search",
        )
        ExerciseList(
            state.listed,
            state.art,
            state.error,
            onRetry = { onEvent(PickerEvent.Retry) },
            onWantArt = { onEvent(PickerEvent.WantArt(it)) },
            onPick = { onEvent(PickerEvent.Pick(it)) },
            header = if (state.query.isBlank()) stringResource(R.string.suggested) else null,
        )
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
