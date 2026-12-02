package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Haptic
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.AskForReply
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadCheckInGoals
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.LoadTodayCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.SaveTodayCheckIn
import com.fernandocorreia.khepri.feature.checkins.ui.components.SCALE_TOP
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * iOS `CheckInsScreen` for today: loads today's check-in and the active goals on appear, on pull and after any write; a
 * newer load replaces one still running. A save runs once however often Save is tapped; a failure keeps the form and
 * shows inline. The save that creates today's check-in celebrates (success haptic) and asks the coach for a note once,
 * giving up after [REPLY_PATIENCE_MS]; no note, a refusal or a failure shows nothing.
 */
@HiltViewModel
class CheckInViewModel
@Inject
constructor(
    private val loadToday: LoadTodayCheckIn,
    private val loadGoals: LoadCheckInGoals,
    private val saveToday: SaveTodayCheckIn,
    private val askForReply: AskForReply,
    private val navigator: Navigator,
    bus: DataChangeBus,
) : ViewModel() {
    private val mutableState = MutableStateFlow(CheckInUiState())
    val state: StateFlow<CheckInUiState> =
        mutableState
            .onStart { launchRefresh(pull = false) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutableState.value)

    private val effectChannel = Channel<CheckInEffect>(Channel.BUFFERED)
    val effects: Flow<CheckInEffect> = effectChannel.receiveAsFlow()

    private var refreshing: Job? = null
    private var replying: Job? = null

    /** Bumped by every save, so a load that started before one does not put back what it replaced. */
    private var saves = 0

    init {
        viewModelScope.launch { bus.reloads(*DataScope.entries.toTypedArray()).collect { launchRefresh(pull = false) } }
    }

    fun onEvent(event: CheckInEvent) {
        when (event) {
            CheckInEvent.Refresh -> launchRefresh(pull = true)
            is CheckInEvent.PresetMood -> preset(event.mood)
            CheckInEvent.Edit -> edit()
            CheckInEvent.Save -> save()
            CheckInEvent.OpenCoach -> navigator.open(AppDestination.Tab(AppTab.Coach))
            CheckInEvent.Back -> navigator.pop()
            is CheckInEvent.Field -> mutableState.update { it.copy(draft = it.draft.with(event)) }
        }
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
            val today = loadToday()
            val goals = if (today is Outcome.Ok) loadGoals() else null
            mutableState.update { state ->
                if (started != saves) state.copy(page = state.page.settled()) else state.loaded(today, goals)
            }
        }
    }

    private fun preset(mood: Int) {
        mutableState.update { state ->
            if (state.editing) state else state.copy(draft = state.draft.copy(mood = mood.coerceIn(1, SCALE_TOP)))
        }
    }

    private fun edit() {
        val today = mutableState.value.today ?: return
        replying?.cancel()
        mutableState.update {
            it.copy(
                editing = true,
                draft = CheckInDraft.of(today),
                save = ActionState.Idle,
                celebration = null,
                reply = ReplyState.None,
            )
        }
    }

    private fun save() {
        val current = mutableState.value
        if (current.save == ActionState.Running || !current.showsForm) return
        val form = current.draft.toForm()
        mutableState.update { it.copy(save = ActionState.Running) }
        viewModelScope.launch {
            when (val outcome = saveToday(form)) {
                is Outcome.Ok -> saved(outcome.value)
                is Outcome.Err -> {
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
                page = Loadable.Content(CheckInPage(checkIn, state.goals())),
                loadError = null,
                editing = false,
                draft = CheckInDraft(),
                save = ActionState.Idle,
                celebration = celebration,
                reply = if (celebration != null) ReplyState.Pending else ReplyState.None,
            )
        }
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
        today: Outcome<SavedCheckIn?>,
        goals: Outcome<List<GoalOption>>?,
    ): CheckInUiState =
        when (today) {
            is Outcome.Ok -> {
                val active = (goals as? Outcome.Ok)?.value ?: goals()
                copy(page = Loadable.Content(CheckInPage(today.value, active)), loadError = null)
            }
            is Outcome.Err ->
                if (page is Loadable.Content) copy(page = page.settled(), loadError = today.error)
                else copy(page = Loadable.Failed(today.error))
        }

    private fun <T> Loadable<T>.settled(): Loadable<T> =
        if (this is Loadable.Content) copy(refreshing = false) else this

    private fun CheckInDraft.with(change: CheckInEvent.Field): CheckInDraft =
        when (change) {
            is CheckInEvent.MoodChanged -> copy(mood = change.value)
            is CheckInEvent.EnergyChanged -> copy(energy = change.value)
            is CheckInEvent.StressChanged -> copy(stress = change.value)
            is CheckInEvent.SleepQualityChanged -> copy(sleepQuality = change.value)
            is CheckInEvent.WinsChanged -> copy(wins = change.value)
            is CheckInEvent.ChallengesChanged -> copy(challenges = change.value)
            is CheckInEvent.NotesChanged -> copy(notes = change.value)
            is CheckInEvent.TagsChanged -> copy(tags = change.value)
            is CheckInEvent.GoalChanged -> copy(goalId = change.goalId)
        }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val REPLY_PATIENCE_MS = 8_000L
    }
}
