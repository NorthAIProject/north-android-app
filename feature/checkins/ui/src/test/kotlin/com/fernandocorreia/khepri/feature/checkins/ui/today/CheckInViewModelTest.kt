package com.fernandocorreia.khepri.feature.checkins.ui.today

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Haptic
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.AskForReply
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckInGoals
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadTodayCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.SaveTodayCheckIn
import com.fernandocorreia.khepri.feature.checkins.ui.FakeCheckInRepository
import com.fernandocorreia.khepri.feature.checkins.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.checkins.ui.created
import com.fernandocorreia.khepri.feature.checkins.ui.filed
import com.fernandocorreia.khepri.feature.checkins.ui.goals
import com.fernandocorreia.khepri.feature.checkins.ui.note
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

    /** Built inside each test, after the extension has set Main. */
    private val model by lazy {
        CheckInViewModel(
            LoadTodayCheckIn(repository),
            LoadCheckInGoals(repository),
            SaveTodayCheckIn(repository, saveBus),
            AskForReply(repository),
            navigator,
            bus,
        )
    }

    private val state
        get() = model.state.value

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun watch() {
        watching.launch(main.dispatcher) { model.state.collect {} }
        watching.launch(main.dispatcher) {
            model.effects.collect { effect ->
                when (effect) {
                    is CheckInEffect.Play -> played += effect.haptic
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
    fun `a nudge's mood presets a new check-in and is ignored while editing today's`() {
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
        assertNull(state.loadError)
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
        assertEquals(error, state.loadError)
    }

    @Test
    fun `goals that fail to load keep the ones shown`() {
        watch()
        repository.goalsResult = Outcome.Err(AppError.Network(interrupted = false))
        send(CheckInEvent.Refresh)
        assertEquals(goals, state.goalOptions)
    }

    @Test
    fun `a write anywhere reloads`() {
        watch()
        bus.changed(DataScope.Training)
        settle()
        assertEquals(2, repository.loads)
    }

    @Test
    fun `a load that started before a save does not undo it`() {
        saveBus = FakeDataChangeBus()
        watch()
        repository.loadGate = CompletableDeferred()
        send(CheckInEvent.Refresh, CheckInEvent.Save)
        assertEquals(created.id, state.today?.id)
        repository.todayResult = Outcome.Ok(null)
        repository.loadGate?.complete(Unit)
        settle()
        assertEquals(created.id, state.today?.id)
        assertFalse((state.page as Loadable.Content).refreshing)
    }

    @Test
    fun `the note opens the coach and Back pops`() {
        watch()
        send(CheckInEvent.OpenCoach, CheckInEvent.Back)
        assertEquals(listOf<AppDestination>(AppDestination.Tab(AppTab.Coach)), navigator.opened)
        assertEquals(1, navigator.pops)
    }
}
