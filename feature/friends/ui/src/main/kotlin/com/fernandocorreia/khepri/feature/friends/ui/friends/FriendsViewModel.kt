package com.fernandocorreia.khepri.feature.friends.ui.friends

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.KudosTaps
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.FeedItem
import com.fernandocorreia.khepri.feature.friends.domain.model.Person
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.usecase.ChangeConnection
import com.fernandocorreia.khepri.feature.friends.domain.usecase.Follow
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadFeed
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadOverview
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadSharing
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SetFeedKudos
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SetHandle
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SetSharing
import com.fernandocorreia.khepri.feature.friends.ui.navigation.PendingInvite
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What Friends reads. */
class FriendsReads
@Inject
constructor(internal val overview: LoadOverview, internal val feed: LoadFeed, internal val sharing: LoadSharing)

/** What Friends changes. */
class FriendsWrites
@Inject
constructor(
    internal val setHandle: SetHandle,
    internal val follow: Follow,
    internal val change: ChangeConnection,
    internal val setSharing: SetSharing,
    internal val setKudos: SetFeedKudos,
)

/** iOS `FriendsScreen`. */
@HiltViewModel
class FriendsViewModel
@Inject
constructor(
    private val reads: FriendsReads,
    private val writes: FriendsWrites,
    private val invites: PendingInvite,
    private val navigator: Navigator,
    private val clock: Clock,
    bus: DataChangeBus,
    saved: SavedStateHandle,
) : ViewModel() {
    /** The page as the server has it. */
    private val held = MutableStateFlow<Cached<FriendsPage>?>(null)
    private val kudos = KudosTaps(viewModelScope, { id, wish -> writes.setKudos(id, wish) }, ::keepKudos)
    private val switches = SharingSwitches(viewModelScope, { writes.setSharing(it) }, ::keepSharing)
    private val shown =
        combine(held, kudos.wishes, switches.wish) { held, kudos, sharing ->
            held?.copy(
                value =
                    held.value.copy(
                        feed = held.value.feed?.map { item -> kudos[item.id]?.let(item::withKudos) ?: item },
                        sharing = sharing ?: held.value.sharing,
                    )
            )
        }
    private val outcomes = Channel<FriendsEffect>(Channel.BUFFERED)
    val effects: Flow<FriendsEffect> = outcomes.receiveAsFlow()
    private val page = LoadedPage(shown, ::read, clock, viewModelScope)
    private val handle = LineSender(viewModelScope, saved, "friends-handle", ::saveHandle)
    private val follow = LineSender(viewModelScope, saved, "friends-follow") { writes.follow(it) }
    private val forms = combine(handle.state, follow.state, switches.error, ::Triple)
    private val own =
        MutableStateFlow(FriendsUiState(zone = clock.zone, handle = handle.state.value, follow = follow.state.value))
    val state: StateFlow<FriendsUiState> =
        combine(page.state, own, kudos.refused, forms, minutes()) { page, own, refused, (handle, follow, sharing), now
                ->
                own.copy(
                    page = page,
                    now = now,
                    handle = handle,
                    follow = follow,
                    sharingError = sharing,
                    refused = own.refused + listOfNotNull(refused),
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Social).collect { page.reload() } }
        viewModelScope.launch {
            invites.connected.collect { connected ->
                if (connected) {
                    own.update { it.copy(connected = true) }
                    outcomes.send(FriendsEffect.Connected)
                    invites.told()
                }
            }
        }
        invites.redeem()
    }

    fun onEvent(event: FriendsEvent) {
        when (event) {
            FriendsEvent.Leaderboard -> navigator.push(Route.Leaderboard)
            is FriendsEvent.Profile -> navigator.push(Route.Profile(event.handle))
            is FriendsEvent.Workout -> open(event)
            is FriendsEvent.Kudos -> kudos.tap(event.item.id, given = !event.item.kudoed)
            is FriendsEvent.OpenAward -> own.update { it.copy(opened = event.award) }
            FriendsEvent.CloseAward -> own.update { it.copy(opened = null) }
            is FriendsEvent.TypeHandle -> handle.type(event.text)
            FriendsEvent.SaveHandle -> handle.send()
            is FriendsEvent.Share -> page()?.sharing?.let { switches.flip(it, event.thing, event.on) }
            is FriendsEvent.TypeFollow -> follow.type(event.text)
            FriendsEvent.Follow -> if (!follow.state.value.typed.isNullOrBlank()) follow.send()
            is FriendsEvent.Change -> change(event.person, event.change)
            FriendsEvent.RedeemInvite -> invites.redeem()
            FriendsEvent.Refresh -> page.refresh()
            FriendsEvent.Back -> navigator.pop()
        }
    }

    private fun page() = held.value?.value

    /** Now, and again as each minute begins. */
    private fun minutes(): Flow<Instant> = flow {
        while (true) {
            emit(clock.instant())
            delay(MINUTE_MS - clock.millis() % MINUTE_MS)
        }
    }

    private fun open(workout: FriendsEvent.Workout) {
        val (author, card) = workout
        author.handle?.let { navigator.push(Route.ProfileWorkout(it, card.id, card.name, author.name)) }
    }

    private suspend fun saveHandle(typed: String): Outcome<Unit> =
        when (val answer = writes.setHandle(typed)) {
            is Outcome.Ok -> {
                held.update { it?.copy(value = it.value.withHandle(answer.value)) }
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }

    private fun change(person: Person, change: ConnectionChange) {
        if (person.id in own.value.changing) return
        own.update { it.copy(changing = it.changing + person.id, refused = it.refused - person.id) }
        viewModelScope.launch {
            val answer = writes.change(person.id, change)
            // Moved at once: until it is read again the row could be asked twice.
            if (answer is Outcome.Ok) held.update { it?.copy(value = it.value.after(person, change)) }
            val error: AppError? = (answer as? Outcome.Err)?.error?.shown()
            own.update {
                it.copy(
                    changing = it.changing - person.id,
                    refused = if (error == null) it.refused else it.refused + (person.id to error),
                )
            }
        }
    }

    private fun keepKudos(id: String, given: Boolean) {
        held.update {
            it?.copy(value = it.value.mapFeed { item -> if (item.id == id) item.withKudos(given) else item })
        }
    }

    private fun keepSharing(sharing: Sharing) {
        held.update { it?.copy(value = it.value.copy(sharing = sharing)) }
    }

    /** The overview decides whether the page is there. The feed or the switches failing keep what they were. */
    private suspend fun read(): Outcome<Unit> = coroutineScope {
        val kudosBefore = kudos.changes
        val savesBefore = switches.saves
        val feed = async { reads.feed() }
        val sharing = async { reads.sharing() }
        when (val overview = reads.overview()) {
            is Outcome.Err -> {
                feed.cancel()
                sharing.cancel()
                overview
            }
            is Outcome.Ok -> {
                val newFeed = feed.await()
                val newSharing = (sharing.await() as? Outcome.Ok)?.value
                val old = page()
                val readFeed = (newFeed as? Outcome.Ok)?.value
                val feedIsNew = old?.feed == null || kudosBefore == kudos.changes
                held.value =
                    Cached(
                        FriendsPage(
                            overview.value,
                            readFeed.takeIf { feedIsNew } ?: old?.feed,
                            (newFeed as? Outcome.Err)?.error?.shown(),
                            newSharing.takeIf { savesBefore == switches.saves } ?: old?.sharing,
                        ),
                        clock.instant(),
                    )
                if (kudosBefore != kudos.changes) page.reload()
                Outcome.Ok(Unit)
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val MINUTE_MS = 60_000L
    }
}

private fun FriendsPage.withHandle(handle: String) = copy(overview = overview.copy(handle = handle))

private fun FriendsPage.after(person: Person, change: ConnectionChange) =
    copy(overview = overview.after(person, change))

private fun FriendsPage.mapFeed(change: (FeedItem) -> FeedItem) = copy(feed = feed?.map(change))
