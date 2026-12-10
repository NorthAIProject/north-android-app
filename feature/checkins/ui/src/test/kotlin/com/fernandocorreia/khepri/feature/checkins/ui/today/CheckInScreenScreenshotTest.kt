package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInStreak
import com.fernandocorreia.khepri.feature.checkins.ui.created
import com.fernandocorreia.khepri.feature.checkins.ui.filed
import com.fernandocorreia.khepri.feature.checkins.ui.goals
import com.fernandocorreia.khepri.feature.checkins.ui.note
import java.util.TimeZone
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class CheckInScreenScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val empty = CheckInUiState(page = Loadable.Content(CheckInPage(null, goals)))
    private val filled =
        empty.copy(
            page = Loadable.Content(CheckInPage(null, goals, CheckInStreak(days = 0, best = 23))),
            draft =
                CheckInDraft(
                    mood = 4,
                    energy = 2,
                    stress = 3,
                    sleepQuality = null,
                    wins = "Long run done, first time under 2 hours.",
                    challenges = "Rain all morning.",
                    notes = "",
                    tags = "travel, race week",
                    goalId = "g1",
                ),
        )
    private val summary =
        CheckInUiState(
            page = Loadable.Content(CheckInPage(filed, goals, CheckInStreak(days = 6, best = 23, restsUsed = 1)))
        )
    private val celebrated =
        CheckInUiState(
            page =
                Loadable.Content(
                    CheckInPage(
                        created.copy(celebration = null),
                        goals,
                        CheckInStreak(days = 7, best = 7, restsHeld = 1, restsUsed = 1),
                    )
                ),
            celebration = created.celebration,
            reply = ReplyState.Pending,
        )
    private var screen by mutableStateOf(empty)
    private val zone = TimeZone.getDefault()

    @Before fun fixZone() = TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))

    @After fun restoreZone() = TimeZone.setDefault(zone)

    private fun show() = shots.show { CheckInContent(screen, onEvent = {}) }

    private fun scrollToSave() =
        compose.onNodeWithTag("check-ins-scroll").performScrollToNode(hasTestTag("check-in-save"))

    @Test
    fun `the filled form in both appearances, large text and Portuguese`() {
        show()
        screen = filled
        shots.capture("check_in_filled_light")
        scrollToSave()
        shots.capture("check_in_filled_light_end")
        shots.appearance = Appearance.Dark
        shots.capture("check_in_filled_dark_end")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        compose.onNodeWithTag("check-ins-scroll").performScrollToNode(hasTestTag("check-in-mood-1"))
        shots.capture("check_in_filled_2x")
        scrollToSave()
        shots.capture("check_in_filled_2x_end")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("check_in_filled_pt_pt_end")
    }

    @Test
    fun `loading, empty, failed, saving and a failed save`() {
        show()
        screen = CheckInUiState()
        shots.capture("check_in_loading")
        screen = empty
        shots.capture("check_in_empty")
        screen = CheckInUiState(page = Loadable.Failed(AppError.Network(interrupted = false)))
        shots.capture("check_in_failed")
        screen = filled.copy(save = ActionState.Running)
        scrollToSave()
        shots.capture("check_in_saving")
        screen = filled.copy(save = ActionState.Failed(AppError.Server(500, "The server is busy. Try again.", null)))
        compose.onNodeWithTag("check-ins-scroll").performScrollToNode(hasTestTag("check-in-save-error"))
        shots.capture("check_in_save_failed")
    }

    @Test
    fun `editing today's check-in saves changes`() {
        show()
        screen = summary.copy(editing = true, draft = CheckInDraft.of(filed))
        scrollToSave()
        shots.capture("check_in_editing_end")
    }

    @Test
    fun `today's summary, the celebration with its note pending and written`() {
        show()
        screen = summary
        shots.capture("check_in_summary")
        screen = celebrated
        shots.capture("check_in_celebration_pending")
        screen = celebrated.copy(reply = ReplyState.Shown(note))
        shots.capture("check_in_celebration_reply")
        shots.appearance = Appearance.Dark
        shots.capture("check_in_celebration_reply_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        screen = summary
        shots.capture("check_in_summary_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        screen = summary.copy(loadError = AppError.Network(interrupted = false))
        shots.capture("check_in_summary_offline_pt_pt")
    }

    @Test
    fun `as the sheet over Today, with Done in place of Back`() {
        shots.show { CheckInContent(screen, onEvent = {}, presentation = CheckInPresentation.Sheet) }
        screen = empty
        shots.capture("check_in_sheet_light")
        screen = celebrated.copy(reply = ReplyState.Shown(note))
        shots.capture("check_in_sheet_celebration_light")
        shots.appearance = Appearance.Dark
        shots.capture("check_in_sheet_celebration_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        screen = empty
        shots.capture("check_in_sheet_2x")
    }
}
