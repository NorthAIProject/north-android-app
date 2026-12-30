package com.fernandocorreia.khepri.feature.progress.ui.fitness

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.FitnessReader
import com.fernandocorreia.khepri.core.common.FitnessReading
import com.fernandocorreia.khepri.core.common.FitnessSpan
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthConnection
import com.fernandocorreia.khepri.core.common.HealthSyncEnd
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.SettingsPageId
import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadFitnessBody
import com.fernandocorreia.khepri.feature.progress.ui.block.BlockLoader
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.page.PageLoads
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/** What the phone says and what the server says load beside each other, and neither waits for the other. */
@Immutable
data class FitnessUiState(
    val isAvailable: Boolean,
    /** The phone's day now: what was read earlier still counts from it. */
    val today: LocalDate,
    val movement: StatsBlock<FitnessReading> = StatsBlock(),
    val body: StatsBlock<FitnessBody> = StatsBlock(),
    val pulling: Boolean = false,
    val sync: FitnessSync = FitnessSync(),
)

/** Health Connect beside what was read from it. */
@Immutable
data class FitnessSync(
    /** This phone could have Health Connect and has not, or has one too old. */
    val canInstall: Boolean = false,
    /** From the tap on Connect until the system's screen is answered. */
    val connecting: Boolean = false,
    /** The system's screen closed with nothing allowed. Asked again, Android may not show it. */
    val refused: Boolean = false,
    val syncing: Boolean = false,
    /** How long ago the last sync was: when it was, and now. Null before the first. */
    val last: LastSync? = null,
    val error: AppError? = null,
)

data class LastSync(val at: Instant, val now: Instant)

sealed interface FitnessEvent {
    /** The screen appeared, back from the weight say. */
    data object Reload : FitnessEvent

    /** Pulled to refresh. */
    data object Refresh : FitnessEvent

    data object Sync : FitnessEvent

    data object Connect : FitnessEvent

    /** The system's permission screen closed, whatever was allowed. */
    data object Answered : FitnessEvent

    data object RetryMovement : FitnessEvent

    data object RetryBody : FitnessEvent

    data object OpenHistory : FitnessEvent

    data object OpenBodyAndGoal : FitnessEvent

    data object OpenHealthConnect : FitnessEvent

    data object Back : FitnessEvent
}

/**
 * iOS `FitnessStore`. What was read from the phone is held here and nowhere else. Connect asks for permissions and
 * reads; it does not switch the sync on, which Settings and the wizard do.
 */
@HiltViewModel
class FitnessViewModel
@Inject
constructor(
    private val reader: FitnessReader,
    private val health: HealthConnection,
    loadBody: LoadFitnessBody,
    private val navigator: Navigator,
    private val clock: Clock,
    private val saved: SavedStateHandle,
    bus: DataChangeBus,
) : ViewModel() {
    private val page = MutableStateFlow(look(FitnessUiState(reader.isAvailable, reader.today)))
    private val movement =
        BlockLoader(viewModelScope) {
            page.update { it.copy(today = reader.today) }
            reader.read(FitnessSpan.All)
        }
    private val body = BlockLoader(viewModelScope) { loadBody() }
    private val loads =
        PageLoads(viewModelScope, bus) { if (reader.isAvailable) listOf(movement, body) else listOf(body) }
    private val asks = Channel<Set<String>>(Channel.BUFFERED)

    /** How long ago the last sync was moves on while the page stays open. */
    private val minutes: Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(MINUTE_MS - clock.millis() % MINUTE_MS)
        }
    }

    /** Permissions for the system's screen to ask for. */
    val effects: Flow<Set<String>> = asks.receiveAsFlow()

    val state: StateFlow<FitnessUiState> =
        combine(page, movement.state, body.state, health.link, minutes) { page, movement, body, link, _ ->
                val last = link.lastSync?.let { LastSync(it.at, clock.instant()) }
                page.copy(movement = movement, body = body, sync = page.sync.copy(last = last))
            }
            .onStart {
                loads.load()
                askForNewKinds()
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), page.value)

    fun onEvent(event: FitnessEvent) {
        when (event) {
            FitnessEvent.Reload -> {
                page.update(::look)
                askIfStillRefused()
                loads.load()
            }
            FitnessEvent.Refresh -> sync(pulled = true)
            FitnessEvent.Sync -> sync(pulled = false)
            FitnessEvent.Connect -> connect()
            FitnessEvent.Answered -> answered()
            FitnessEvent.RetryMovement -> movement.reload()
            FitnessEvent.RetryBody -> body.reload()
            FitnessEvent.OpenHistory -> navigator.push(Route.ActivityHistory)
            FitnessEvent.OpenBodyAndGoal -> navigator.push(Route.BodyAndGoal)
            FitnessEvent.OpenHealthConnect -> navigator.push(Route.SettingsPage(SettingsPageId.HealthConnect))
            FitnessEvent.Back -> navigator.close(Route.Fitness)
        }
    }

    /**
     * Health Connect can be installed, or removed, while the app is away. A failed sync is not said again on return:
     * the app's own may have ended well since.
     */
    private fun look(page: FitnessUiState) =
        page.copy(
            isAvailable = reader.isAvailable,
            sync = page.sync.copy(canInstall = health.availability == HealthAvailability.NeedsInstall, error = null),
        )

    /** Allowed in Health Connect itself meanwhile, the card must not go on saying that nothing is. */
    private fun askIfStillRefused() {
        if (!page.value.sync.refused) return
        viewModelScope.launch {
            val isAllowed = (health.access() as? Outcome.Ok)?.value?.anythingAllowed == true
            if (isAllowed) page.update { it.copy(sync = it.sync.copy(refused = false)) }
        }
    }

    /**
     * Someone who syncs already is asked, once, for the kinds of data added since. Not again when the activity was
     * recreated behind the system's screen, whose answer may not be recorded yet.
     */
    private fun askForNewKinds() {
        if (saved.get<Boolean>(ASKED_FOR_NEW) == true || !reader.isAvailable) return
        saved[ASKED_FOR_NEW] = true
        viewModelScope.launch {
            val isNew = health.link.first().enabled && (health.access() as? Outcome.Ok)?.value?.hasNewKinds == true
            if (isNew) asks.trySend(health.wanted())
        }
    }

    private fun connect() {
        if (page.value.sync.connecting) return
        page.update { it.copy(sync = it.sync.copy(connecting = true, refused = false)) }
        asks.trySend(health.wanted())
    }

    private fun answered() {
        viewModelScope.launch {
            val allowed = (health.answered(switchOn = false) as? Outcome.Ok)?.value
            page.update { it.copy(sync = it.sync.copy(connecting = false, refused = allowed == false)) }
            val sends = allowed == true && health.link.first().enabled && !page.value.sync.syncing
            if (sends) sync(pulled = false) else loads.load(restart = true)
        }
    }

    /** Sends what is new if the sync is on, then reads again: a sync that sent something has the page do that. */
    private fun sync(pulled: Boolean) {
        if (page.value.sync.syncing) {
            // The gesture shows it is heard, and ends with the sync under way.
            if (pulled) page.update { it.copy(pulling = true) }
            return
        }
        page.update { it.copy(pulling = pulled, sync = it.sync.copy(syncing = true, error = null)) }
        viewModelScope.launch {
            val end = if (reader.isAvailable) health.sync() else Outcome.Ok(HealthSyncEnd.Off)
            val error = (end as? Outcome.Err)?.error?.takeIf { it != AppError.SignedOut }
            page.update { it.copy(sync = it.sync.copy(error = error)) }
            if (end != Outcome.Ok(HealthSyncEnd.Done)) loads.load().joinAll()
            page.update { it.copy(pulling = false, sync = it.sync.copy(syncing = false)) }
        }
    }

    private companion object {
        const val ASKED_FOR_NEW = "asked-for-new"
        const val MINUTE_MS = 60_000L
    }
}
