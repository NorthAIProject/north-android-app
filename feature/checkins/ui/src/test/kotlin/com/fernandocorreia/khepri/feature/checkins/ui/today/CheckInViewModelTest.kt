package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Haptic
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInStreak
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.AskForReply
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.DeleteCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckInGoals
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.SaveTodayCheckIn
import com.fernandocorreia.khepri.feature.checkins.ui.FakeCheckInRepository
import com.fernandocorreia.khepri.feature.checkins.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.checkins.ui.TODAY
import com.fernandocorreia.khepri.feature.checkins.ui.created
import com.fernandocorreia.khepri.feature.checkins.ui.earlier
import com.fernandocorreia.khepri.feature.checkins.ui.filed
import com.fernandocorreia.khepri.feature.checkins.ui.goals
import com.fernandocorreia.khepri.feature.checkins.ui.note
import java.time.Clock
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** Plain tests on a hand-advanced Main: `stateIn` and `viewModelScope` launches only run when the scheduler runs. */
class CheckInViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeCheckInRepository()
    private val navigator = FakeNavigator()
    private val bus = FakeDataChangeBus()

    /** Where saves announce themselves; the screen's own bus unless a test needs a save it does not hear. */
    private var saveBus = bus
    private val watching = CoroutineScope(SupervisorJob())
    private val played = mutableListOf<Haptic>()
    private var nothingKept = 0
    private val saved = SavedStateHandle()

    /** Built inside each test, after the extension has set Main. */
    private val model by lazy { build(saved) }

    private fun build(handle: SavedStateHandle, clock: Clock = noonOn(0)) =
        CheckInViewModel(
            LoadCheckIns(repository),
            LoadCheckInGoals(repository),
            SaveTodayCheckIn(repository, saveBus, immediateAccountWrites()),
            AskForReply(repository),
            DeleteCheckIn(repository, saveBus, immediateAccountWrites()),
            navigator,
            bus,
            clock,
            handle,
        )

    private fun noonOn(daysAfterToday: Long): Clock =
        Clock.fixed(TODAY.plusDays(daysAfterToday).atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    /** What the process saved, as a new process reads it back. */
    private fun afterProcessDeath() = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })

    private val state
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun watch() {
        watching.launch(main.dispatcher) { model.state.collect {} }
        watching.launch(main.dispatcher) {
            model.effects.collect { effect ->
                when (effect) {
                    is CheckInEffect.Play -> played += effect.haptic
                    CheckInEffect.NothingKept -> nothingKept++
                }
            }
        }
        settle()
    }

    private fun send(vararg events: CheckInEvent) {
        events.forEach(model::onEvent)
        settle()
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `the summary reads times in the app clock's zone`() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        val model = build(SavedStateHandle(), Clock.fixed(TODAY.atTime(12, 0).atZone(tokyo).toInstant(), tokyo))
        assertEquals(tokyo, model.state.value.zone)
    }

    @Test
    fun `a day with no check-in shows the form at 3 and 3, with the active goals`() {
        watch()
        assertEquals(Loadable.Content(CheckInPage(null, goals)), state.page)
        assertTrue(state.showsForm)
        assertEquals(CheckInDraft(), state.draft)
        assertEquals(3 to 3, state.draft.mood to state.draft.energy)
        assertEquals(goals, state.goalOptions)
    }

    @Test
    fun `today's check-in shows as a summary, and Edit fills the form from it`() {
        repository.todayResult = Outcome.Ok(filed)
        watch()
        assertFalse(state.showsForm)
        send(CheckInEvent.Edit)
        assertTrue(state.showsForm)
        assertEquals(
            CheckInDraft(4, 2, 3, 5, "Long run done.", "Rain all morning.", "Legs heavy.", "travel, race week", "g1"),
            state.draft,
        )
    }

    @Test
    fun `a nudge's mood presets a new check-in and is ignored once today's is filed`() {
        watch()
        send(CheckInEvent.PresetMood(4))
        assertEquals(4, state.draft.mood)
        repository.todayResult = Outcome.Ok(filed)
        bus.changed(DataScope.Day)
        settle()
        send(CheckInEvent.Edit, CheckInEvent.PresetMood(1))
        assertEquals(4, state.draft.mood)
        assertEquals(2, state.draft.energy)
    }

    @Test
    fun `a double tap on Save sends one request`() {
        repository.saveGate = CompletableDeferred()
        watch()
        send(CheckInEvent.Save, CheckInEvent.Save)
        assertEquals(ActionState.Running, state.save)
        repository.saveGate?.complete(Unit)
        settle()
        assertEquals(1, repository.saves.size)
    }

    @Test
    fun `the form is sent as typed, tags parsed`() {
        watch()
        send(
            CheckInEvent.MoodChanged(5),
            CheckInEvent.EnergyChanged(1),
            CheckInEvent.StressChanged(2),
            CheckInEvent.SleepQualityChanged(4),
            CheckInEvent.SleepQualityChanged(null),
            CheckInEvent.WinsChanged("Ran"),
            CheckInEvent.ChallengesChanged("Rain"),
            CheckInEvent.NotesChanged("Tired"),
            CheckInEvent.TagsChanged(" travel, #long-run ,, Travel"),
            CheckInEvent.GoalChanged("g2"),
            CheckInEvent.Save,
        )
        assertEquals(
            listOf(CheckInForm(5, 1, 2, null, listOf("travel", "long-run"), "g2", "Ran", "Rain", "Tired")),
            repository.saves,
        )
    }

    @Test
    fun `a failed save keeps every field, shows the error and plays the error haptic`() {
        val error = AppError.Network(interrupted = false)
        repository.saveResult = Outcome.Err(error)
        watch()
        send(CheckInEvent.MoodChanged(5), CheckInEvent.WinsChanged("Ran"), CheckInEvent.Save)
        assertEquals(ActionState.Failed(error), state.save)
        assertEquals(CheckInDraft(mood = 5, wins = "Ran"), state.draft)
        assertTrue(state.showsForm)
        assertNull(state.celebration)
        assertEquals(listOf(Haptic.Error), played)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `the save that creates today celebrates, then shows the coach's note`() {
        repository.replyGate = CompletableDeferred()
        watch()
        send(CheckInEvent.Save)
        assertEquals(created.celebration, state.celebration)
        assertEquals(ReplyState.Pending, state.reply)
        assertEquals(created.id, state.today?.id)
        assertFalse(state.showsForm)
        assertEquals(listOf(Haptic.Success), played)
        repository.replyGate?.complete(Unit)
        settle()
        assertEquals(ReplyState.Shown(note), state.reply)
        assertEquals(1, repository.replies)
        assertEquals(listOf(DataScope.Day), bus.emitted)
    }

    @Test
    fun `a declined account sees no note, no error and no gate`() {
        repository.replyResult = Outcome.Ok(null)
        watch()
        send(CheckInEvent.Save)
        assertEquals(ReplyState.None, state.reply)
        assertEquals(ActionState.Idle, state.save)
        assertNull(state.error)
        assertEquals(created.celebration, state.celebration)
    }

    @Test
    fun `a failed note or one slower than 8 s shows nothing, and is asked once`() {
        repository.replyResult = Outcome.Err(AppError.Server(500, "down", null))
        watch()
        send(CheckInEvent.Save)
        assertEquals(ReplyState.None, state.reply)

        repository.replyResult = Outcome.Ok(note)
        repository.replyGate = CompletableDeferred()
        repository.saveResult = Outcome.Ok(created)
        repository.todayResult = Outcome.Ok(null)
        bus.changed(DataScope.Day)
        settle()
        send(CheckInEvent.Save)
        main.dispatcher.scheduler.advanceTimeBy(7_999)
        settle()
        assertEquals(ReplyState.Pending, state.reply)
        main.dispatcher.scheduler.advanceTimeBy(1)
        settle()
        assertEquals(ReplyState.None, state.reply)
        assertEquals(2, repository.replies)
    }

    @Test
    fun `an edit saves without a celebration or a note`() {
        repository.todayResult = Outcome.Ok(filed)
        repository.saveResult = Outcome.Ok(filed.copy(mood = 1))
        watch()
        send(CheckInEvent.Edit, CheckInEvent.MoodChanged(1), CheckInEvent.Save)
        assertNull(state.celebration)
        assertEquals(ReplyState.None, state.reply)
        assertEquals(0, repository.replies)
        assertEquals(emptyList<Haptic>(), played)
        assertEquals(1, state.today?.mood)
        assertFalse(state.editing)
    }

    @Test
    fun `Edit takes the celebration and the note away`() {
        watch()
        send(CheckInEvent.Save)
        assertEquals(ReplyState.Shown(note), state.reply)
        send(CheckInEvent.Edit)
        assertNull(state.celebration)
        assertEquals(ReplyState.None, state.reply)
    }

    @Test
    fun `a failed load with nothing on screen fails, one over content keeps it and says so`() {
        val error = AppError.Network(interrupted = false)
        repository.todayResult = Outcome.Err(error)
        watch()
        assertEquals(Loadable.Failed(error), state.page)
        repository.todayResult = Outcome.Ok(filed)
        send(CheckInEvent.Refresh)
        assertEquals(filed, state.today)
        repository.todayResult = Outcome.Err(error)
        send(CheckInEvent.Refresh)
        assertEquals(Loadable.Content(CheckInPage(filed, goals)), state.page)
        assertEquals(error, state.error)
    }

    @Test
    fun `goals that fail to load keep the ones shown`() {
        watch()
        repository.goalsResult = Outcome.Err(AppError.Network(interrupted = false))
        send(CheckInEvent.Refresh)
        assertEquals(goals, state.goalOptions)
    }

    @Test
    fun `a write to the day or to goals reloads, any other does not`() {
        watch()
        bus.changed(DataScope.Training)
        settle()
        assertEquals(1, repository.loads)
        bus.changed(DataScope.Goals)
        settle()
        assertEquals(2, repository.loads)
        bus.changed(DataScope.Day)
        settle()
        assertEquals(3, repository.loads)
    }

    @Test
    fun `the save announces the day, reloads once for the streak, and the celebration and note survive it`() {
        repository.streakAfterSave = CheckInStreak(days = 1, best = 1)
        watch()
        assertEquals(CheckInStreak.None, state.streak)
        send(CheckInEvent.Save)
        assertEquals(listOf(DataScope.Day), bus.emitted)
        assertEquals(2, repository.loads)
        assertEquals(CheckInStreak(days = 1, best = 1), state.streak)
        assertEquals(created.celebration, state.celebration)
        assertEquals(ReplyState.Shown(note), state.reply)
        assertFalse(state.showsForm)
        bus.changed(DataScope.Day)
        settle()
        assertEquals(3, repository.loads, "only the save's own announcement is skipped")
    }

    @Test
    fun `a reload while editing keeps what was typed`() {
        repository.todayResult = Outcome.Ok(filed)
        watch()
        send(CheckInEvent.Edit, CheckInEvent.WinsChanged("Long run done. PB."))
        bus.changed(DataScope.Day)
        settle()
        assertEquals(2, repository.loads)
        assertTrue(state.editing)
        assertEquals("Long run done. PB.", state.draft.wins)
    }

    @Test
    fun `past midnight while editing, the form keeps its words and files a new day, as iOS`() {
        repository.todayResult = Outcome.Ok(filed)
        watch()
        send(CheckInEvent.Edit, CheckInEvent.MoodChanged(1))
        repository.todayResult = Outcome.Ok(null)
        send(CheckInEvent.Refresh)
        assertNull(state.today)
        assertTrue(state.showsForm)
        assertEquals(CheckInDraft.of(filed).copy(mood = 1), state.draft)
        send(CheckInEvent.Save)
        assertEquals(1, repository.saves.single().mood)
        assertEquals(created.celebration, state.celebration)
    }

    @Test
    fun `the form survives process death the same day, and is dropped on another`() {
        repository.todayResult = Outcome.Ok(filed)
        watch()
        send(CheckInEvent.Edit, CheckInEvent.MoodChanged(5), CheckInEvent.TagsChanged("travel"))
        val restored = build(afterProcessDeath()).state.value
        assertTrue(restored.editing)
        assertEquals(CheckInDraft.of(filed).copy(mood = 5, tags = "travel"), restored.draft)
        val nextDay = build(afterProcessDeath(), noonOn(1)).state.value
        assertFalse(nextDay.editing)
        assertEquals(CheckInDraft(), nextDay.draft)
    }

    @Test
    fun `a saved form is not restored`() {
        watch()
        send(CheckInEvent.MoodChanged(5), CheckInEvent.Save)
        val restored = build(afterProcessDeath()).state.value
        assertEquals(CheckInDraft(), restored.draft)
        assertFalse(restored.editing)
    }

    @Test
    fun `the goal menu opens, and a pick closes it`() {
        watch()
        send(CheckInEvent.GoalMenu(open = true))
        assertTrue(state.goalMenuOpen)
        send(CheckInEvent.GoalChanged("g2"))
        assertFalse(state.goalMenuOpen)
        assertEquals("g2", state.draft.goalId)
    }

    @Test
    fun `a load that started before a save gives way to the save's own reload`() {
        saveBus = FakeDataChangeBus()
        watch()
        repository.loadGate = CompletableDeferred()
        send(CheckInEvent.Refresh, CheckInEvent.Save)
        assertEquals(created.id, state.today?.id)
        repository.loadGate?.complete(Unit)
        settle()
        assertEquals(created.id, state.today?.id)
        assertFalse((state.page as Loadable.Content).refreshing)
        assertEquals(3, repository.loads)
    }

    @Test
    fun `the note closes the sheet and opens the coach, Back pops and Done only closes the sheet`() {
        watch()
        send(CheckInEvent.OpenCoach, CheckInEvent.Back)
        assertEquals(listOf<AppDestination>(AppDestination.Tab(AppTab.Coach)), navigator.opened)
        assertEquals(listOf<Route>(Sheet.CheckInFlow), navigator.closed)
        assertEquals(1, navigator.pops)
        send(CheckInEvent.Done, CheckInEvent.Done)
        assertEquals(listOf<Route>(Sheet.CheckInFlow, Sheet.CheckInFlow, Sheet.CheckInFlow), navigator.closed)
        assertEquals(1, navigator.pops)
    }

    @Test
    fun `a new screen keeps nothing to say, and one back with a half-filled form brings it back`() {
        watch()
        send(CheckInEvent.MoodChanged(2))
        assertEquals(0, nothingKept)
        val revived = build(afterProcessDeath())
        assertEquals(2, revived.state.value.draft.mood)
        assertNothingKept(revived, expected = 0)
    }

    @Test
    fun `back after process death with nothing typed, after a save, or with yesterday's form, nothing is kept`() {
        watch()
        assertNothingKept(build(afterProcessDeath()), expected = 1)
        send(CheckInEvent.MoodChanged(2), CheckInEvent.Save)
        assertNothingKept(build(afterProcessDeath()), expected = 1)
        val typedYesterday = SavedStateHandle()
        build(typedYesterday).onEvent(CheckInEvent.MoodChanged(2))
        val stale = SavedStateHandle(typedYesterday.keys().associateWith { typedYesterday.get<Any?>(it) })
        assertNothingKept(build(stale, clock = noonOn(1)), expected = 1)
    }

    private fun assertNothingKept(model: CheckInViewModel, expected: Int) {
        var said = 0
        watching.launch(main.dispatcher) { model.effects.collect { if (it == CheckInEffect.NothingKept) said++ } }
        settle()
        assertEquals(expected, said)
    }

    @Test
    fun `an earlier day opens in its own sheet and goes when it is deleted`() {
        repository.earlier = earlier
        watch()
        assertEquals(earlier, state.earlier)
        send(CheckInEvent.EditEarlier("c0"))
        assertEquals(listOf<Route>(Sheet.EditCheckIn("c0")), navigator.pushed)
        repository.earlierGate = CompletableDeferred()
        send(CheckInEvent.DeleteEarlier("c0"), CheckInEvent.DeleteEarlier("c0"))
        assertEquals(setOf("c0"), state.deleting)
        repository.earlierGate?.complete(Unit)
        settle()
        assertEquals(listOf("c0"), repository.deletes)
        assertEquals(listOf("c-1"), state.earlier.map { it.id })
        assertEquals(emptySet<String>(), state.deleting)
        assertEquals(2, repository.loads)
    }

    @Test
    fun `a delete that fails keeps the day and says why`() {
        repository.earlier = earlier
        repository.refusal = AppError.Network(interrupted = false)
        watch()
        send(CheckInEvent.DeleteEarlier("c0"))
        assertEquals(earlier, state.earlier)
        assertEquals(repository.refusal, state.error)
        assertEquals(emptySet<String>(), state.deleting)
    }

    @Test
    fun `the earlier days stay on screen as today's is filed`() {
        repository.earlier = earlier
        watch()
        repository.loadGate = CompletableDeferred()
        send(CheckInEvent.Save)
        assertEquals(earlier, state.earlier)
    }
}
