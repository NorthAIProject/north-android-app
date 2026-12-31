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
import com.fernandocorreia.khepri.feature.crews.ui.components.previewAna
import com.fernandocorreia.khepri.feature.crews.ui.components.previewBoard
import com.fernandocorreia.khepri.feature.crews.ui.components.previewCrew
import com.fernandocorreia.khepri.feature.crews.ui.components.previewLeo
import com.fernandocorreia.khepri.feature.crews.ui.join.JoinCrewContent
import com.fernandocorreia.khepri.feature.crews.ui.join.JoinCrewEvent
import com.fernandocorreia.khepri.feature.crews.ui.join.JoinCrewUiState
import com.fernandocorreia.khepri.feature.crews.ui.list.CrewsContent
import com.fernandocorreia.khepri.feature.crews.ui.list.CrewsEvent
import com.fernandocorreia.khepri.feature.crews.ui.list.CrewsUiState
import com.fernandocorreia.khepri.feature.crews.ui.list.NewCrew
import com.fernandocorreia.khepri.feature.crews.ui.space.BoardQuestion
import com.fernandocorreia.khepri.feature.crews.ui.space.CrewSpaceContent
import com.fernandocorreia.khepri.feature.crews.ui.space.CrewSpaceEvent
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

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)
    private val alone = previewCrew.copy(id = "c2", name = "Everybody who trains before breakfast", members = 1)
    private var list by mutableStateOf(CrewsUiState(loaded(listOf(previewCrew, alone))))
    private var space by mutableStateOf(CrewSpaceUiState("Morning runners", loaded(previewBoard)))
    private var join by mutableStateOf(JoinCrewUiState(previewCrew))
    private val events = mutableListOf<Any>()

    private fun <T> loaded(value: T) = PageState(Loadable.Content(value))

    private fun show(content: @Composable () -> Unit) = shots.show {
        Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground) { content() }
    }

    private fun showList() = show { CrewsContent(list, { events += it }) }

    private fun showSpace() = show { CrewSpaceContent(space, { events += it }) }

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
        showSpace()
        shots.everyVariant("crew")
    }

    @Test
    fun `a member's board, without a challenge`() {
        val members = previewBoard.members.map { it.copy(isOwner = it.id == previewLeo.id) }
        space = space.copy(page = loaded(previewBoard.copy(members = members, challenge = null, isOwner = false)))
        showSpace()
        shots.everyVariant("crew_member")
    }

    @Test
    @Config(qualifiers = "w360dp-h1300dp-xhdpi")
    fun `what was refused is said where it was asked`() {
        space =
            space.copy(
                refused = mapOf(previewLeo.id to offline),
                changing = setOf(previewAna.id),
                challengeError = offline,
                leaveError = offline,
            )
        showSpace()
        shots.capture("crew_refused")
    }

    @Test
    fun `waiting and failed, under the name it was opened with`() {
        space = CrewSpaceUiState("Morning runners")
        showSpace()
        shots.capture("crew_loading")
        space = CrewSpaceUiState("Morning runners", PageState(Loadable.Failed(offline)))
        shots.capture("crew_failed")
    }

    @Test
    fun `the questions, and no longer in the crew`() {
        space = space.copy(question = BoardQuestion.Block(previewLeo))
        showSpace()
        shots.everyVariant("crew_block", shots::captureScreen)
        tap("crew-yes")
        space = space.copy(question = BoardQuestion.Leave)
        shots.captureScreen("crew_leave")
        tap("crew-no")
        space = space.copy(question = null, isGone = true)
        shots.captureScreen("crew_gone")
        tap("crew-gone")
        assertEquals(listOf(CrewSpaceEvent.Yes, CrewSpaceEvent.No, CrewSpaceEvent.Back), events)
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
