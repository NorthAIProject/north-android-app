package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Haptic
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.AskForReply
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.DeleteCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckInGoals
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.SaveTodayCheckIn
import com.fernandocorreia.khepri.feature.checkins.ui.components.SCALE_TOP
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * iOS `CheckInsScreen`: loads the check-ins, the streak and the active goals on appear, on pull and after a write to
 * the day or to goals; a newer load replaces one still running. A save runs once however often Save is tapped; a
 * failure keeps the form and shows inline; a success reloads, as iOS `didWrite`. The save that creates today's check-in
 * celebrates (success haptic) and asks the coach for a note once, giving up after [REPLY_PATIENCE_MS]; no note, a
 * refusal or a failure shows nothing. The form survives process death through [CheckInDraftStore]; a reload, even one
 * past midnight, never touches it. Back after process death with no form kept, it says [CheckInEffect.NothingKept].
 */
@HiltViewModel
class CheckInViewModel
@Inject
constructor(
    private val loadCheckIns: LoadCheckIns,
    private val loadGoals: LoadCheckInGoals,
    private val saveToday: SaveTodayCheckIn,
    private val askForReply: AskForReply,
    private val deleteCheckIn: DeleteCheckIn,
    private val navigator: Navigator,
    bus: DataChangeBus,
    clock: Clock,
    saved: SavedStateHandle,
) : ViewModel() {
    private val drafts = CheckInDraftStore(saved, clock)
    private val kept = drafts.restore()
    private val revived = drafts.revived()
    private val mutableState =
        MutableStateFlow(
            CheckInUiState(editing = kept?.editing ?: false, draft = kept?.draft ?: CheckInDraft(), zone = clock.zone)
        )
    val state: StateFlow<CheckInUiState> =
        mutableState
            // The device zone can change while the screen lives; the summary follows it, as Today does.
            .map { it.copy(zone = clock.zone) }
            .onStart { launchRefresh(pull = false) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutableState.value)

    private val effectChannel = Channel<CheckInEffect>(Channel.BUFFERED)
    val effects: Flow<CheckInEffect> = effectChannel.receiveAsFlow()

    private var refreshing: Job? = null
    private var replying: Job? = null

    /** Bumped by every save, so a load that started before one does not put back what it replaced. */
    private var saves = 0

    /**
     * Set while a save runs: its own announcement on the bus is skipped, whenever it arrives, as the save reloads by
     * itself once it has landed (iOS `loadedVersion`). A failed save announces nothing, so a write elsewhere that took
     * the flag meanwhile gets its reload then.
     */
    private var ownEcho = false

    init {
        if (revived && kept == null) effectChannel.trySend(CheckInEffect.NothingKept)
        viewModelScope.launch {
            bus.reloads(DataScope.Day, DataScope.Goals).collect {
                if (ownEcho) ownEcho = false else launchRefresh(pull = false)
            }
        }
    }

    fun onEvent(event: CheckInEvent) {
        when (event) {
            CheckInEvent.Refresh -> launchRefresh(pull = true)
            is CheckInEvent.PresetMood -> preset(event.mood)
            CheckInEvent.Edit -> edit()
            is CheckInEvent.EditEarlier -> navigator.push(Sheet.EditCheckIn(event.id))
            is CheckInEvent.DeleteEarlier -> deleteEarlier(event.id)
            CheckInEvent.Save -> save()
            CheckInEvent.OpenCoach -> {
                navigator.close(Sheet.CheckInFlow)
                navigator.open(AppDestination.Tab(AppTab.Coach))
            }
            CheckInEvent.Back -> navigator.pop()
            CheckInEvent.Done -> navigator.close(Sheet.CheckInFlow)
            is CheckInEvent.GoalMenu -> mutableState.update { it.copy(goalMenuOpen = event.open) }
            is CheckInEvent.GoalChanged -> updateForm { it.copy(draft = it.draft.with(event), goalMenuOpen = false) }
            is CheckInEvent.Field -> updateForm { it.copy(draft = it.draft.with(event)) }
        }
    }

    /** Changes the form and keeps it for process death. */
    private fun updateForm(change: (CheckInUiState) -> CheckInUiState) {
        val next = mutableState.updateAndGet(change)
        drafts.keep(KeptForm(next.draft, next.editing))
    }

    private fun launchRefresh(pull: Boolean) {
        refreshing?.cancel()
        mutableState.update { state ->
            when (val page = state.page) {
                is Loadable.Failed -> state.copy(page = Loadable.Loading)
                is Loadable.Content -> if (pull) state.copy(page = page.copy(refreshing = true)) else state
                Loadable.Loading -> state
            }
        }
        val started = saves
        refreshing = viewModelScope.launch {
            val today = loadCheckIns()
            val goals = if (today is Outcome.Ok) loadGoals() else null
            mutableState.update { state ->
                if (started != saves) state.copy(page = state.page.settled()) else state.loaded(today, goals)
            }
        }
    }

    private fun preset(mood: Int) {
        updateForm { state ->
            if (state.today != null) state else state.copy(draft = state.draft.copy(mood = mood.coerceIn(1, SCALE_TOP)))
        }
    }

    private fun edit() {
        val today = mutableState.value.today ?: return
        replying?.cancel()
        updateForm {
            it.copy(
                editing = true,
                draft = CheckInDraft.of(today),
                save = ActionState.Idle,
                celebration = null,
                reply = ReplyState.None,
            )
        }
    }

    /** The day goes at once when it is gone; the reload it announces brings the streak without it. */
    private fun deleteEarlier(id: String) {
        if (id in mutableState.value.deleting) return
        mutableState.update { it.copy(deleting = it.deleting + id, error = null) }
        viewModelScope.launch {
            val failure = (deleteCheckIn(id) as? Outcome.Err)?.error?.takeUnless { it is AppError.NotFound }
            mutableState.update { state ->
                if (failure == null) state.without(id)
                else state.copy(deleting = state.deleting - id, error = failure.shown())
            }
        }
    }

    private fun save() {
        val current = mutableState.value
        if (current.save == ActionState.Running || !current.showsForm) return
        val form = current.draft.toForm()
        mutableState.update { it.copy(save = ActionState.Running) }
        viewModelScope.launch {
            ownEcho = true
            when (val outcome = saveToday(form)) {
                is Outcome.Ok -> saved(outcome.value)
                is Outcome.Err -> {
                    if (!ownEcho) launchRefresh(pull = false)
                    ownEcho = false
                    mutableState.update { it.copy(save = ActionState.Failed(outcome.error)) }
                    effectChannel.trySend(CheckInEffect.Play(Haptic.Error))
                }
            }
        }
    }

    private fun saved(checkIn: SavedCheckIn) {
        saves++
        val celebration = checkIn.celebration
        mutableState.update { state ->
            state.copy(
                page = Loadable.Content(CheckInPage(checkIn, state.goals(), state.streak, state.earlier)),
                error = null,
                editing = false,
                draft = CheckInDraft(),
                save = ActionState.Idle,
                celebration = celebration,
                reply = if (celebration != null) ReplyState.Pending else ReplyState.None,
                goalMenuOpen = false,
            )
        }
        drafts.clear()
        launchRefresh(pull = false)
        replying?.cancel()
        if (celebration == null) return
        effectChannel.trySend(CheckInEffect.Play(Haptic.Success))
        replying = viewModelScope.launch {
            val reply = (withTimeoutOrNull(REPLY_PATIENCE_MS) { askForReply() } as? Outcome.Ok)?.value
            mutableState.update { it.copy(reply = reply?.let(ReplyState::Shown) ?: ReplyState.None) }
        }
    }

    private fun CheckInUiState.goals(): List<GoalOption> = (page as? Loadable.Content)?.value?.goals.orEmpty()

    /**
     * A load that failed over content keeps the content and shows the error above it; goals that failed keep theirs.
     */
    private fun CheckInUiState.loaded(
        today: Outcome<CheckIns>,
        goals: Outcome<List<GoalOption>>?,
    ): CheckInUiState =
        when (today) {
            is Outcome.Ok -> {
                val active = (goals as? Outcome.Ok)?.value ?: goals()
                val loaded = today.value
                copy(
                    page = Loadable.Content(CheckInPage(loaded.today, active, loaded.streak, loaded.earlier)),
                    error = null,
                )
            }
            is Outcome.Err ->
                if (page is Loadable.Content) copy(page = page.settled(), error = today.error)
                else copy(page = Loadable.Failed(today.error))
        }

    private fun <T> Loadable<T>.settled(): Loadable<T> =
        if (this is Loadable.Content) copy(refreshing = false) else this

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val REPLY_PATIENCE_MS = 8_000L
    }
}
