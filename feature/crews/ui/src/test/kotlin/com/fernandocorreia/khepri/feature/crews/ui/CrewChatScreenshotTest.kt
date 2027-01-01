package com.fernandocorreia.khepri.feature.crews.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewRole
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction
import com.fernandocorreia.khepri.feature.crews.domain.model.NotifyLevel
import com.fernandocorreia.khepri.feature.crews.domain.model.Outgoing
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.domain.model.ReportReason
import com.fernandocorreia.khepri.feature.crews.domain.model.SendProgress
import com.fernandocorreia.khepri.feature.crews.domain.model.actions
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelEvent
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelUiState
import com.fernandocorreia.khepri.feature.crews.ui.chat.ComposerState
import com.fernandocorreia.khepri.feature.crews.ui.chat.FeedState
import com.fernandocorreia.khepri.feature.crews.ui.chat.MessageMenu
import com.fernandocorreia.khepri.feature.crews.ui.chat.MessageQuestion
import com.fernandocorreia.khepri.feature.crews.ui.chat.Pins
import com.fernandocorreia.khepri.feature.crews.ui.chat.PinsState
import com.fernandocorreia.khepri.feature.crews.ui.chat.ReportForm
import com.fernandocorreia.khepri.feature.crews.ui.chat.Rules
import com.fernandocorreia.khepri.feature.crews.ui.chat.RulesState
import com.fernandocorreia.khepri.feature.crews.ui.components.previewChat
import com.fernandocorreia.khepri.feature.crews.ui.components.previewMessages
import com.fernandocorreia.khepri.feature.crews.ui.components.previewReader
import com.fernandocorreia.khepri.feature.crews.ui.components.previewSpace
import com.fernandocorreia.khepri.feature.crews.ui.space.CrewSpaceContent
import com.fernandocorreia.khepri.feature.crews.ui.space.CrewSpaceEvent
import com.fernandocorreia.khepri.feature.crews.ui.space.CrewSpaceUiState
import com.fernandocorreia.khepri.feature.crews.ui.space.Gone
import com.fernandocorreia.khepri.feature.crews.ui.space.Mute
import com.fernandocorreia.khepri.feature.crews.ui.space.NotifyChoices
import com.fernandocorreia.khepri.feature.crews.ui.space.NotifyForm
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h700dp-xhdpi")
class CrewChatScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val offline = AppError.Network(interrupted = false)
    private var page by
        mutableStateOf(CrewSpaceUiState("Runners", previewReader, space = previewSpace, chat = previewChat))
    private val events = mutableListOf<Any>()
    private val leos = previewMessages[1]

    private fun show(content: @Composable () -> Unit) = shots.show {
        Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground) { content() }
    }

    private fun showPage() = show { CrewSpaceContent(page, { events += it }) {} }

    private fun chat(change: (ChannelUiState) -> ChannelUiState) {
        page = page.copy(chat = change(previewChat))
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun told() = events.map { (it as? CrewSpaceEvent.Channel)?.event ?: it }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `a channel with one of each row`() {
        showPage()
        shots.everyVariant("crew_chat")
    }

    @Test
    fun `touch and hold opens the menu, a swipe replies, and TalkBack has both`() {
        showPage()
        events.clear()
        val row = compose.onNodeWithTag("message-2")
        row.performTouchInput { longClick() }
        row.performTouchInput { swipeRight() }
        compose.waitForIdle()
        val reply = ChannelEvent.Act(MessageAction.Reply, leos)
        assertEquals(listOf(ChannelEvent.OpenMenu(leos), reply), told())
        events.clear()
        val spoken = row.fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertEquals(leos.actions("u1", CrewRole.Owner).size, spoken.size)
        compose.runOnIdle { spoken.first { it.label == "Reply" }.action() }
        assertEquals(listOf(reply), told())
        tap("reaction-fire")
        assertEquals(ChannelEvent.React(Reaction.Fire, leos), told().last())
        val pill = compose.onNodeWithTag("reaction-fire").fetchSemanticsNode()
        assertEquals(true, pill.config.getOrNull(SemanticsProperties.Selected))
    }

    @Test
    fun `what was stored can be read and not acted on`() {
        chat { it.copy(feed = it.feed.copy(isLoaded = false)) }
        showPage()
        events.clear()
        compose.onNodeWithTag("message-2").performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(emptyList<Any>(), told())
    }

    @Test
    fun `an empty channel, waiting and failed`() {
        chat { ChannelUiState("general", FeedState(isLoaded = true)) }
        showPage()
        shots.everyVariant("crew_chat_empty")
        chat { ChannelUiState("general") }
        shots.capture("crew_chat_loading")
        chat { ChannelUiState("general", FeedState(error = offline)) }
        shots.capture("crew_chat_failed")
        page = CrewSpaceUiState("Runners", previewReader, error = offline)
        shots.capture("crew_chat_no_crew")
    }

    @Test
    fun `what is on its way, and an error over it`() {
        val items =
            listOf(
                Outgoing("1", "On my way", null, SendProgress.Sending),
                Outgoing("2", "Wait for me, @leo", null, SendProgress.Failed(offline)),
                Outgoing("3", "Is it raining?", null, SendProgress.NeedsRules),
            )
        chat { it.copy(outgoing = items, writeError = offline) }
        showPage()
        shots.everyVariant("crew_chat_outgoing")
        events.clear()
        listOf("outgoing-retry", "outgoing-discard", "outgoing-rules", "crew-error-dismiss").forEach(::tap)
        assertEquals(
            listOf(
                ChannelEvent.Retry("2"),
                ChannelEvent.Discard("2"),
                ChannelEvent.ShowRules,
                ChannelEvent.ForgetError,
            ),
            told(),
        )
    }

    @Test
    fun `replying and editing`() {
        chat { it.copy(composer = ComposerState("Me too", replyTo = leos)) }
        showPage()
        shots.everyVariant("crew_chat_reply")
        tap("send")
        tap("composer-plain")
        assertEquals(listOf(ChannelEvent.Send, ChannelEvent.PlainMessage), told().takeLast(2))
        chat { it.copy(composer = ComposerState("Me! Make it 6:45", editing = previewMessages[2])) }
        shots.capture("crew_chat_edit")
    }

    @Test
    fun `the menu of a message`() {
        show { MessageMenu(leos, leos.actions("u1", CrewRole.Owner), onEvent = { events += it }) }
        shots.everyVariant("crew_message_menu")
        tap("react-heart")
        // Pinned already: it offers the opposite.
        tap("message-unpin")
        val expected = listOf(ChannelEvent.React(Reaction.Heart, leos), ChannelEvent.Act(MessageAction.Unpin, leos))
        assertEquals(expected, events)
    }

    @Test
    fun `the questions`() {
        chat { it.copy(question = MessageQuestion.Block(leos)) }
        showPage()
        shots.captureScreen("crew_message_block")
        events.clear()
        tap("message-yes")
        chat { it.copy(question = MessageQuestion.Delete(leos)) }
        shots.captureScreen("crew_message_delete")
        tap("message-no")
        assertEquals(listOf(ChannelEvent.Yes, ChannelEvent.No), told())
    }

    @Test
    fun `no longer in the crew`() {
        show { Gone { events += "ok" } }
        shots.captureScreen("crew_gone")
        tap("crew-gone")
        assertEquals(listOf<Any>("ok"), events)
    }

    @Test
    fun `the pins`() {
        var pins by mutableStateOf(PinsState(previewMessages.subList(1, 3)))
        show { Pins(pins, null, CrewRole.Member, previewReader, { events += it }) }
        shots.everyVariant("crew_pins")
        pins = PinsState(emptyList())
        shots.capture("crew_pins_empty")
        pins = PinsState(error = offline)
        shots.capture("crew_pins_failed")
        tap("pins-error-retry")
        tap("pins-done")
        assertEquals(listOf<Any>(ChannelEvent.ReloadPins, ChannelEvent.ClosePins), events)
    }

    @Test
    fun `reporting takes a reason`() {
        show { ReportForm(onEvent = { events += it }) }
        tap("report-send")
        tap("report-hate")
        shots.everyVariant("crew_report")
        tap("report-send")
        assertEquals(listOf<Any>(ChannelEvent.Report(ReportReason.Hate, "")), events)
    }

    @Test
    fun `the rules`() {
        var rules by mutableStateOf(RulesState())
        show { Rules(rules, onAgree = { events += "agree" }) }
        shots.everyVariant("crew_rules")
        tap("crew-rules-agree")
        assertEquals(listOf<Any>("agree"), events)
        rules = RulesState(error = offline)
        shots.capture("crew_rules_failed")
    }

    @Test
    fun `what may notify you`() {
        val now = previewReader.now.toInstant()
        val until = now + Duration.ofHours(20)
        val form = NotifyForm(NotifyLevel.Mentions, Mute.Current(until), Mute.choices(until, now))
        show { NotifyChoices(form, previewReader.now, { events += it }) }
        shots.everyVariant("crew_notify")
        tap("mute-2")
        val change = events.single() as CrewSpaceEvent.EditNotify
        assertEquals(Mute.Hour, change.change(form).mute)
    }
}
