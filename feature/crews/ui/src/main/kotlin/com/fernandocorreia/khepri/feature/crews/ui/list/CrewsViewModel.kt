package com.fernandocorreia.khepri.feature.crews.ui.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.CrewUnread
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.UnreadCounts
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.isFinal
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewName
import com.fernandocorreia.khepri.feature.crews.domain.usecase.CreateCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LoadCrews
import com.fernandocorreia.khepri.feature.crews.ui.components.named
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The crew being named, in its dialog. [crewsBefore] are the ids of your crews when it was sent, while nobody knows
 * whether that made it: a crew of this name that is not one of them is the answer that was lost.
 */
data class NewCrew(
    val name: String = "",
    val creating: Boolean = false,
    val error: AppError? = null,
    val crewsBefore: Set<String>? = null,
) {
    val canCreate: Boolean
        get() = name.isNotBlank() && !creating
}

data class CrewsUiState(
    val page: PageState<List<Crew>> = PageState(),
    val naming: NewCrew? = null,
    val unread: UnreadCounts = UnreadCounts(),
)

sealed interface CrewsEvent {
    data class Open(val crew: Crew) : CrewsEvent

    data object New : CrewsEvent

    data class Name(val text: String) : CrewsEvent

    data object Create : CrewsEvent

    data object CloseNew : CrewsEvent

    data object Refresh : CrewsEvent

    data object Back : CrewsEvent
}

/**
 * iOS `CrewsScreen`. The name being typed survives process death. Sending it twice makes two crews, so when the answer
 * was lost the list is read first for the crew it may have made.
 */
@HiltViewModel
class CrewsViewModel
@Inject
constructor(
    private val load: LoadCrews,
    private val unread: CrewUnread,
    private val create: CreateCrew,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
    clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val page = LoadedPage(load.observe(), ::read, clock, viewModelScope)
    private val naming =
        MutableStateFlow(
            saved.get<String>(NAME)?.let { NewCrew(it, crewsBefore = saved.get<List<String>>(BEFORE)?.toSet()) }
        )
    val state: StateFlow<CrewsUiState> =
        combine(page.state, naming, unread.counts, ::CrewsUiState)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                CrewsUiState(naming = naming.value),
            )

    init {
        viewModelScope.launch { bus.reloads(DataScope.Crews).collect { page.reload() } }
    }

    fun onEvent(event: CrewsEvent) {
        when (event) {
            is CrewsEvent.Open -> open(event.crew)
            CrewsEvent.New -> name(NewCrew())
            is CrewsEvent.Name -> if (isEditable()) name(NewCrew(CrewName.capped(event.text)))
            CrewsEvent.Create -> naming.value?.takeIf(NewCrew::canCreate)?.let(::create)
            CrewsEvent.CloseNew -> if (isEditable()) name(null)
            CrewsEvent.Refresh -> page.refresh()
            CrewsEvent.Back -> navigator.close(Route.Section("crews"))
        }
    }

    private suspend fun read(): Outcome<Unit> {
        unread.refresh()
        return load().map {}
    }

    /** Through the planner, so a second tap finds the space the first one opened. */
    private fun open(crew: Crew) = navigator.open(AppDestination.CrewChannel(crew.id, null, crew.name))

    private val known: List<Crew>?
        get() = (state.value.page.content as? Loadable.Content)?.value

    private fun isEditable() = naming.value?.creating == false

    private fun name(new: NewCrew?) {
        saved[NAME] = new?.name
        saved[BEFORE] = new?.crewsBefore?.let(::ArrayList)
        naming.value = new
    }

    private fun create(new: NewCrew) {
        val sent =
            new.copy(
                creating = true,
                error = null,
                crewsBefore = new.crewsBefore ?: known?.map(Crew::id)?.toSet(),
            )
        name(sent)
        viewModelScope.launch {
            val answer = (if (new.crewsBefore == null) null else made(sent)) ?: createOrFind(sent)
            when (answer) {
                is Outcome.Ok -> {
                    name(null)
                    open(answer.value)
                }
                is Outcome.Err -> {
                    val before = sent.crewsBefore.takeUnless { answer.error.isFinal }
                    name(NewCrew(new.name, error = answer.error.shown()?.named(), crewsBefore = before))
                    page.reload()
                }
            }
        }
    }

    private suspend fun createOrFind(sent: NewCrew): Outcome<Crew> {
        val answer = create(sent.name)
        val isLost = answer is Outcome.Err && !answer.error.isFinal
        return if (isLost) made(sent) as? Outcome.Ok ?: answer else answer
    }

    /**
     * The crew [sent] made although its answer never came; null when there is none. Nor can anyone tell when your crews
     * were never read before it was sent: one of that name may be an older one.
     */
    private suspend fun made(sent: NewCrew): Outcome<Crew>? {
        val before = sent.crewsBefore ?: return null
        return when (val crews = load()) {
            is Outcome.Ok ->
                crews.value.find { it.name == sent.name.trim() && it.id !in before }?.let { Outcome.Ok(it) }
            is Outcome.Err -> crews
        }
    }

    private companion object {
        const val NAME = "new-crew-name"
        const val BEFORE = "new-crew-before"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
