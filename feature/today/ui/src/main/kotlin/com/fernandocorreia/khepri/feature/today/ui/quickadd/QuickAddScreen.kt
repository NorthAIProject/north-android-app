package com.fernandocorreia.khepri.feature.today.ui.quickadd

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Haptic
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.capture.CaptureComposer
import com.fernandocorreia.khepri.core.ui.perform
import com.fernandocorreia.khepri.feature.today.ui.R as TodayR
import com.fernandocorreia.khepri.feature.today.ui.components.DoneHeader
import java.time.LocalDate

@Composable
fun QuickAddScreen(viewModel: QuickAddViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    HoldSheet(state.isAdding)
    CollectEffects(viewModel.effects) { view.perform(Haptic.Success) }
    QuickAddContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun QuickAddContent(state: QuickAddUiState, onEvent: (QuickAddEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().imePadding().testTag("quick-add-sheet")) {
        DoneHeader(
            stringResource(R.string.add_to_your_day),
            onDone = { onEvent(QuickAddEvent.Done) },
            tag = "quick-add-done",
            enabled = !state.isAdding,
        )
        Column(
            Modifier.fillMaxSize()
                .testTag("quick-add-scroll")
                .verticalScroll(rememberScrollState())
                .padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
        ) {
            Sentence(state, onEvent)
            WaterSection(state, onEvent)
            CaffeineSection(state, onEvent)
            SupplementSection(state, onEvent)
            ScreenTimeSection(state, onEvent)
            TrackerSection(state, onEvent)
            Links(enabled = !state.isAdding, onOpen = { onEvent(QuickAddEvent.Open(it)) })
        }
    }
}

@Composable
private fun Sentence(state: QuickAddUiState, onEvent: (QuickAddEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        Eyebrow(
            stringResource(R.string.log_anything),
            Modifier.padding(horizontal = KhepriTheme.spacing.lg).semantics { heading() },
        )
        CaptureComposer(
            stringResource(R.string.drank_500_ml_and_slept_7_hours),
            state.capture,
            onEvent = { onEvent(QuickAddEvent.Capture(it)) },
        )
        Text(
            stringResource(R.string.water_sleep_habits_weight_a_check_in_or),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg),
        )
    }
}

/** The full screen of what the sheet only skims. */
private enum class Link(@StringRes val label: Int, @DrawableRes val icon: Int, val destination: AppDestination) {
    Food(R.string.food, TodayR.drawable.ic_food, AppDestination.Section("nutrition")),
    CheckIn(R.string.check_in_3, TodayR.drawable.ic_mood, AppDestination.Section("check-ins")),
    Sleep(R.string.sleep, TodayR.drawable.ic_sleep, AppDestination.Section("care")),
    Workout(R.string.workout, TodayR.drawable.ic_workout, AppDestination.Tab(AppTab.Training)),
}

@Composable
private fun Links(enabled: Boolean, onOpen: (AppDestination) -> Unit) {
    GroupedSection(header = stringResource(R.string.more)) {
        Link.entries.forEach { link ->
            NavigationRow(
                stringResource(link.label),
                onClick = { onOpen(link.destination) },
                icon = painterResource(link.icon),
                enabled = enabled,
                modifier = Modifier.testTag("open-${link.name.lowercase()}"),
            )
        }
    }
}

@Preview
@Composable
private fun QuickAddPreview() {
    KhepriTheme { QuickAddContent(QuickAddUiState(LocalDate.of(2026, 12, 23)), onEvent = {}) }
}
