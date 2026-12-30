package com.fernandocorreia.khepri.feature.progress.ui.fitness

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.common.FitnessReading
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DailyAmount
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.FitnessWorkout
import com.fernandocorreia.khepri.core.model.WorkoutKind
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.calendarWeek
import com.fernandocorreia.khepri.core.ui.fitness.FitnessWeekCard
import com.fernandocorreia.khepri.core.ui.rememberHealthAsk
import com.fernandocorreia.khepri.feature.progress.domain.model.CalorieGoal
import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockContent
import com.fernandocorreia.khepri.feature.progress.ui.components.RefreshError
import com.fernandocorreia.khepri.feature.progress.ui.page.PushedPage
import com.fernandocorreia.khepri.feature.progress.ui.page.ReloadOnStart
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * iOS `FitnessScreen`: the week, recent workouts, weight and goal, and how steps and VO2 max go. Movement is read on
 * the phone, so it shows before anything has synced and with no connection.
 */
@Composable
fun FitnessScreen(viewModel: FitnessViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ask = rememberHealthAsk { viewModel.onEvent(FitnessEvent.Answered) }
    CollectEffects(viewModel.effects) { ask(it) }
    ReloadOnStart { viewModel.onEvent(FitnessEvent.Reload) }
    FitnessContent(state, viewModel::onEvent, modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FitnessContent(state: FitnessUiState, onEvent: (FitnessEvent) -> Unit, modifier: Modifier = Modifier) {
    PushedPage(
        stringResource(R.string.fitness),
        { onEvent(FitnessEvent.Back) },
        "fitness",
        modifier,
        actions = { if (state.isAvailable) SyncAction(state.sync.syncing, { onEvent(FitnessEvent.Sync) }) },
    ) { inner ->
        PullToRefreshBox(state.pulling, { onEvent(FitnessEvent.Refresh) }, inner.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize()
                    .testTag("fitness-scroll")
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = KhepriTheme.spacing.lg)
                    .padding(top = KhepriTheme.spacing.sm, bottom = KhepriTheme.spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
            ) {
                Cards(state, onEvent)
            }
        }
    }
}

@Composable
private fun ColumnScope.Cards(state: FitnessUiState, onEvent: (FitnessEvent) -> Unit) {
    val reading = state.movement.value
    when {
        !state.isAvailable -> HealthConnectCard(state, onEvent)
        reading == null ->
            SurfaceCard { BlockContent(state.movement, "fitness-movement", { onEvent(FitnessEvent.RetryMovement) }) {} }
        else -> {
            state.movement.refreshError?.let { RefreshError(it, "fitness") }
            state.sync.error?.let { RefreshError(it, "fitness-sync") }
            if (reading.snapshot.isEmpty) HealthConnectCard(state, onEvent)
            val firstDay = calendarWeek(appLocale()).first()
            val week = remember(reading, state.today, firstDay) { reading.week(state.today, firstDay) }
            FitnessWeekCard(week)
            SyncedRow(state.sync, { onEvent(FitnessEvent.OpenHealthConnect) })
            RecentWorkouts(
                reading.snapshot.workouts,
                week.workouts,
                reading.zone,
                { onEvent(FitnessEvent.OpenHistory) },
            )
        }
    }
    WeightAndGoal(state.body, { onEvent(FitnessEvent.OpenBodyAndGoal) }, { onEvent(FitnessEvent.RetryBody) })
    if (reading != null) {
        StepsCard(reading)
        Vo2MaxCard(reading, state.body.value, state.today)
    }
}

internal val previewToday: LocalDate = LocalDate.of(2026, 11, 26)
private val previewNow = previewToday.atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC)

internal val previewReading = run {
    val today = previewToday
    fun days(vararg values: Double, every: Long = 1) = values.mapIndexed { index, value ->
        DailyAmount(today.minusDays((values.size - 1 - index) * every), value)
    }
    fun workout(kind: WorkoutKind, ago: Long, minutes: Long, meters: Double? = null) =
        FitnessWorkout(
            "$kind-$ago",
            kind,
            today.minusDays(ago).atTime(LocalTime.of(7, 15)).toInstant(ZoneOffset.UTC),
            Duration.ofMinutes(minutes),
            meters,
        )
    FitnessReading(
        FitnessSnapshot(
            steps = days(9_410.0, 8_620.0, 13_150.0, 9_870.0, 6_480.0, 11_030.0, 7_920.0, 12_880.0, 9_120.0, 6_840.0),
            distanceKm = days(9.5, 6.7, 5.1),
            workouts =
                listOf(
                    workout(WorkoutKind.Run, ago = 1, minutes = 38, meters = 6_200.0),
                    workout(WorkoutKind.Strength, ago = 3, minutes = 45),
                    workout(WorkoutKind.Ride, ago = 5, minutes = 111, meters = 31_400.0),
                    workout(WorkoutKind.Yoga, ago = 8, minutes = 25),
                ),
            vo2Max = days(40.8, 41.2, 41.1, 41.9, every = 12),
        ),
        ZoneOffset.UTC,
    )
}

internal val previewBody =
    FitnessBody(
        72.4,
        LocalDate.of(1990, 5, 1),
        "female",
        CalorieGoal("maintenance", calories = 2_274.0, proteinG = 142.0),
    )

internal val previewFitness =
    FitnessUiState(
        true,
        previewToday,
        StatsBlock(Loadable.Content(previewReading)),
        StatsBlock(Loadable.Content(previewBody)),
        sync = FitnessSync(last = LastSync(previewNow.minus(Duration.ofHours(2)), previewNow)),
    )

internal val previewFitnessEmpty =
    FitnessUiState(
        true,
        previewToday,
        StatsBlock(Loadable.Content(previewReading.copy(snapshot = FitnessSnapshot()))),
        StatsBlock(Loadable.Content(FitnessBody())),
    )

@Preview(heightDp = 1500)
@Composable
private fun FitnessPreview() {
    KhepriTheme { FitnessContent(previewFitness, onEvent = {}) }
}

@Preview
@Composable
private fun FitnessEmptyPreview() {
    KhepriTheme { FitnessContent(previewFitnessEmpty, onEvent = {}) }
}

@Preview
@Composable
private fun FitnessLoadingPreview() {
    KhepriTheme { FitnessContent(FitnessUiState(isAvailable = true, previewToday), onEvent = {}) }
}

@Preview
@Composable
private fun FitnessFailedPreview() {
    val failed = Loadable.Failed(AppError.Storage)
    KhepriTheme {
        FitnessContent(FitnessUiState(true, previewToday, StatsBlock(failed), StatsBlock(failed)), onEvent = {})
    }
}
