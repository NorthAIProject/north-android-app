package com.fernandocorreia.khepri.feature.training.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.Staleness
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityHistory
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityKind
import com.fernandocorreia.khepri.feature.training.domain.model.ActivitySession
import com.fernandocorreia.khepri.feature.training.domain.model.MuscleHeat
import com.fernandocorreia.khepri.feature.training.domain.model.TrainedMuscle
import com.fernandocorreia.khepri.feature.training.ui.activity.HistoryContent
import com.fernandocorreia.khepri.feature.training.ui.activity.LogActivityContent
import com.fernandocorreia.khepri.feature.training.ui.activity.LogActivityEvent
import com.fernandocorreia.khepri.feature.training.ui.activity.LogActivityUiState
import com.fernandocorreia.khepri.feature.training.ui.components.PageState
import com.fernandocorreia.khepri.feature.training.ui.library.LibraryContent
import com.fernandocorreia.khepri.feature.training.ui.library.LibraryEvent
import com.fernandocorreia.khepri.feature.training.ui.library.LibraryUiState
import com.fernandocorreia.khepri.feature.training.ui.muscles.MusclesContent
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class LibraryAndActivityScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)
    private val stale =
        Staleness(offline = true, Instant.parse("2026-10-14T07:05:00Z"), LocalDate.of(2026, 10, 14), ZoneOffset.UTC)

    /** Light, dark, then large Portuguese text. */
    private fun everyVariant(name: String) {
        shots.capture(name)
        shots.appearance = Appearance.Dark
        shots.capture("${name}_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("${name}_2x_pt_pt")
        shots.language = "en"
        shots.fontScale = 1f
    }

    @Test
    fun `the library`() {
        val rows =
            listOf(listing("push-up", "Push-Up", hasArt = true), listing("row", "Bent-Over Row, chest supported"))
        val events = mutableListOf<LibraryEvent>()
        var state by mutableStateOf(LibraryUiState(listed = rows, art = mapOf("push-up" to artwork)))
        shots.show { OnBackground { LibraryContent(state, onEvent = { events += it }) } }
        everyVariant("library")
        state = state.copy(stale = stale)
        shots.capture("library_offline")
        state = LibraryUiState(isSheet = true, muscle = "delts", query = "zzz", listed = emptyList())
        shots.capture("library_muscle_nothing")
        compose.onNodeWithTag("library-muscle").performSemanticsAction(SemanticsActions.OnClick)
        shots.captureScreen("library_menu")
        compose.onNodeWithTag("library-muscle-0").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(LibraryEvent.Filter(null), events.last { it is LibraryEvent.Filter })
        state = LibraryUiState(error = offline)
        shots.capture("library_failed")
        state = LibraryUiState()
        shots.capture("library_loading")
    }

    @Test
    fun muscles() {
        val heat =
            MuscleHeat(
                7,
                listOf(
                    TrainedMuscle("quads", 0.92, LocalDate.of(2026, 10, 14)),
                    TrainedMuscle("delts", 0.4, LocalDate.of(2026, 10, 12)),
                    TrainedMuscle("chest", 0.05, LocalDate.of(2026, 10, 9)),
                    TrainedMuscle("abs", 0.0),
                ),
            )
        var state by mutableStateOf(PageState(Loadable.Content(heat)))
        shots.show { MusclesContent(state, onEvent = {}) }
        everyVariant("muscles")
        state = PageState(Loadable.Failed(offline))
        shots.capture("muscles_failed")
        state = PageState()
        shots.capture("muscles_loading")
    }

    @Test
    fun `what was done lately`() {
        val start = Instant.parse("2026-10-14T07:00:00Z")
        val sessions =
            listOf(
                ActivitySession("1", "Strength training (general)", start, minutes = 65, calories = 412.4),
                ActivitySession("2", "Walking", start.minusSeconds(90_000), minutes = 25),
            )
        var state by mutableStateOf(PageState(Loadable.Content(ActivityHistory(sessions, emptyList())), stale))
        shots.show { HistoryContent(state, ZoneOffset.UTC, onEvent = {}) }
        everyVariant("history")
        state = PageState(Loadable.Content(ActivityHistory(emptyList(), emptyList())))
        shots.capture("history_empty")
        state = PageState(Loadable.Failed(offline))
        shots.capture("history_failed")
        compose.onNodeWithTag("log-activity").assertIsNotEnabled()
    }

    @Test
    fun `an activity to log`() {
        val now = LocalDateTime.of(2026, 10, 14, 18, 30)
        val kinds =
            listOf(
                ActivityKind("running", "Running (9.8 km/h)", "cardio"),
                ActivityKind("walking", "Walking", "cardio"),
                ActivityKind("strength_training", "Strength training (general)", "strength"),
            )
        val events = mutableListOf<LogActivityEvent>()
        var state by
            mutableStateOf(LogActivityUiState(now.minusHours(1), now, kinds, code = "running", distance = "5,2"))
        shots.show { OnBackground { LogActivityContent(state, onEvent = { events += it }) } }
        everyVariant("log_activity")
        compose.onNodeWithTag("log-kind").performSemanticsAction(SemanticsActions.OnClick)
        shots.captureScreen("log_activity_menu")
        compose.onNodeWithTag("log-kind-2").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("log-date").performSemanticsAction(SemanticsActions.OnClick)
        shots.captureScreen("log_activity_date")
        compose.onNodeWithTag("date-dialog-ok").performSemanticsAction(SemanticsActions.OnClick)
        val wanted =
            listOf(LogActivityEvent.Kind("strength_training"), LogActivityEvent.Date(LocalDate.of(2026, 10, 14)))
        assertEquals(wanted, events)
        state = state.copy(code = null, distance = "0", error = offline)
        shots.capture("log_activity_failed")
        compose.onNodeWithTag("sheet-save").assertIsNotEnabled()
        state = state.copy(kinds = emptyList(), distance = "")
        shots.capture("log_activity_no_kinds")
        compose.onNodeWithTag("log-retry").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(LogActivityEvent.Retry, events.last())
    }
}
