package com.fernandocorreia.khepri.feature.crews.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.crews.ui.board.BoardQuestion
import com.fernandocorreia.khepri.feature.crews.ui.board.CrewBoardContent
import com.fernandocorreia.khepri.feature.crews.ui.board.CrewBoardEvent
import com.fernandocorreia.khepri.feature.crews.ui.board.CrewBoardUiState
import com.fernandocorreia.khepri.feature.crews.ui.components.previewAna
import com.fernandocorreia.khepri.feature.crews.ui.components.previewBoard
import com.fernandocorreia.khepri.feature.crews.ui.components.previewChat
import com.fernandocorreia.khepri.feature.crews.ui.components.previewCrew
import com.fernandocorreia.khepri.feature.crews.ui.components.previewLeo
import com.fernandocorreia.khepri.feature.crews.ui.components.previewReader
import com.fernandocorreia.khepri.feature.crews.ui.components.previewSpace
import com.fernandocorreia.khepri.feature.crews.ui.join.JoinCrewContent
import com.fernandocorreia.khepri.feature.crews.ui.join.JoinCrewEvent
import com.fernandocorreia.khepri.feature.crews.ui.join.JoinCrewUiState
import com.fernandocorreia.khepri.feature.crews.ui.list.CrewsContent
import com.fernandocorreia.khepri.feature.crews.ui.list.CrewsEvent
import com.fernandocorreia.khepri.feature.crews.ui.list.CrewsUiState
import com.fernandocorreia.khepri.feature.crews.ui.list.NewCrew
import com.fernandocorreia.khepri.feature.crews.ui.space.CrewHalf
import com.fernandocorreia.khepri.feature.crews.ui.space.CrewSpaceContent
import com.fernandocorreia.khepri.feature.crews.ui.space.CrewSpaceUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h700dp-xhdpi")
class CrewsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val crewPage = CrewSpaceUiState("Morning runners", previewReader, space = previewSpace, chat = previewChat)
    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)
    private val alone = previewCrew.copy(id = "c2", name = "Everybody who trains before breakfast", members = 1)
    private var list by mutableStateOf(CrewsUiState(loaded(listOf(previewCrew, alone))))
    private var board by mutableStateOf(CrewBoardUiState(loaded(previewBoard)))
    private var join by mutableStateOf(JoinCrewUiState(previewCrew))
    private val events = mutableListOf<Any>()

    private fun <T> loaded(value: T) = PageState(Loadable.Content(value))

    private fun show(content: @Composable () -> Unit) = shots.show {
        Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground) { content() }
    }

    private fun showList() = show { CrewsContent(list, { events += it }) }

    private fun showBoard() = show {
        CrewSpaceContent(crewPage.copy(half = CrewHalf.Challenge), { events += it }) {
            CrewBoardContent(board, { events += it })
        }
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    }

    @Test
    fun `the crews`() {
        showList()
        shots.everyVariant("crews")
        tap("crew-c1")
        tap("new-crew")
        assertEquals(listOf(CrewsEvent.Open(previewCrew), CrewsEvent.New), events)
    }

    @Test
    fun `no crews, waiting and failed`() {
        showList()
        list = CrewsUiState(loaded(emptyList()))
        shots.everyVariant("crews_empty")
        list = CrewsUiState()
        shots.capture("crews_loading")
        list = CrewsUiState(PageState(Loadable.Failed(offline)))
        shots.capture("crews_failed")
    }

    @Test
    fun `a new crew, refused`() {
        list = list.copy(naming = NewCrew("Leg day", error = offline))
        showList()
        shots.everyVariant("crews_new", shots::captureScreen)
    }

    @Test
    @Config(qualifiers = "w360dp-h1100dp-xhdpi")
    fun `the owner's board`() {
        showBoard()
        shots.everyVariant("crew")
    }

    @Test
    fun `a member's board, without a challenge`() {
        val members = previewBoard.members.map { it.copy(isOwner = it.id == previewLeo.id) }
        board = board.copy(page = loaded(previewBoard.copy(members = members, challenge = null, isOwner = false)))
        showBoard()
        shots.everyVariant("crew_member")
    }

    @Test
    @Config(qualifiers = "w360dp-h1300dp-xhdpi")
    fun `what was refused is said where it was asked`() {
        board =
            board.copy(
                refused = mapOf(previewLeo.id to offline),
                changing = setOf(previewAna.id),
                challengeError = offline,
                leaveError = offline,
            )
        showBoard()
        shots.capture("crew_refused")
    }

    @Test
    fun `the board, waiting and failed`() {
        board = CrewBoardUiState()
        showBoard()
        shots.capture("crew_loading")
        board = CrewBoardUiState(PageState(Loadable.Failed(offline)))
        shots.capture("crew_failed")
    }

    @Test
    fun `the board's questions`() {
        board = board.copy(question = BoardQuestion.Block(previewLeo))
        showBoard()
        shots.everyVariant("crew_block", shots::captureScreen)
        tap("crew-yes")
        board = board.copy(question = BoardQuestion.Leave)
        shots.captureScreen("crew_leave")
        tap("crew-no")
        assertEquals(listOf(CrewBoardEvent.Yes, CrewBoardEvent.No), events)
    }

    @Test
    fun `whether to join`() {
        show { JoinCrewContent(join, { events += it }) }
        shots.everyVariant("join_crew")
        tap("join-crew-join")
        assertEquals(listOf(JoinCrewEvent.Join), events)
        join = JoinCrewUiState(previewCrew, error = offline)
        shots.capture("join_crew_offline")
        val full = AppError.FieldValidation("This crew is full.", emptyMap())
        join = JoinCrewUiState(previewCrew, error = full, isOver = true)
        shots.capture("join_crew_full")
        join = JoinCrewUiState(error = AppError.NotFound(null), isOver = true)
        shots.everyVariant("join_crew_none")
        join = JoinCrewUiState(error = offline)
        shots.capture("join_crew_failed")
        join = JoinCrewUiState()
        shots.capture("join_crew_loading")
    }
}
