package com.fernandocorreia.khepri.feature.crews.ui.space

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.CrewUnread
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewChannel
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewLiveEvent
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.model.closesCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.FollowCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LoadCrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.usecase.SetCrewNotify
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelEvent
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelStore
import com.fernandocorreia.khepri.feature.crews.ui.chat.OneAtATime
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the page asks about the crew itself, and as whom. */
class SpaceAccess
@Inject
constructor(
    internal val load: LoadCrewSpace,
    internal val follow: FollowCrew,
    internal val setNotify: SetCrewNotify,
    internal val signedIn: SignedInState,
    internal val unread: CrewUnread,
    internal val bus: DataChangeBus,
)

/**
 * A crew's page (iOS `CrewSpaceScreen`): which half is in front, the open channel, and the crew's live stream for as
 * long as somebody looks at the page, on either half. The Challenge half has its own ViewModel.
 */
@HiltViewModel(assistedFactory = CrewSpaceViewModel.Factory::class)
class CrewSpaceViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.CrewSpace,
    private val crew: SpaceAccess,
    stores: ChannelStore.Factory,
    private val navigator: Navigator,
    private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val channel = OpenChannel(route.crewId, stores, saved, viewModelScope, onMissing = ::load)
    private val notify = NotifySettings(route.crewId, crew.setNotify, clock)
    private val own = MutableStateFlow(CrewSpaceUiState(route.name, reader(), saved[HALF] ?: CrewHalf.Chat))
    val state: StateFlow<CrewSpaceUiState> =
        combine(own, channel.state, notify.form, crew.signedIn.account) { own, chat, form, _ ->
                own.copy(chat = chat, notifying = form, reader = reader())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    private val loading = OneAtATime()
    private var following: Job? = null

    /** The channel somebody asked for that the crew has not shown yet. */
    private var wanted: String? = channel.lastId ?: route.channelId

    init {
        viewModelScope.launch {
            crew.load.stored(route.crewId)?.let(::showStored)
            load()
        }
        // Blocked on the other half or in Friends, somebody's messages go from the chat too; the stream does not say.
        viewModelScope.launch {
            crew.bus.reloads(DataScope.Social).collect { channel.store?.onEvent(ChannelEvent.Reload) }
        }
    }

    fun onEvent(event: CrewSpaceEvent) {
        when (event) {
            is CrewSpaceEvent.Show -> show(event.half)
            is CrewSpaceEvent.OpenChannel -> own.value.space?.channel(event.id)?.let(::open)
            is CrewSpaceEvent.Reopened -> reopen(event.channelId)
            is CrewSpaceEvent.Channel -> channel.store?.onEvent(event.event)
            CrewSpaceEvent.ShowNotify -> own.value.space?.let(notify::open)
            is CrewSpaceEvent.EditNotify -> notify.edit(event.change)
            CrewSpaceEvent.SaveNotify ->
                viewModelScope.launch {
                    notify.save { level, mutedUntil ->
                        own.update { it.copy(space = it.space?.copy(notify = level, mutedUntil = mutedUntil)) }
                    }
                }
            CrewSpaceEvent.CloseNotify -> notify.close()
            CrewSpaceEvent.Reload -> load()
            CrewSpaceEvent.ForgetError -> own.update { it.copy(error = null) }
            CrewSpaceEvent.Started -> follow()
            CrewSpaceEvent.Stopped -> {
                following?.cancel()
                crew.unread.refresh()
            }
            CrewSpaceEvent.Back -> navigator.close(route)
        }
    }

    private fun show(half: CrewHalf) {
        saved[HALF] = half
        own.update { it.copy(half = half) }
    }

    /** To the chat, on the channel that was asked for. One this page has not heard of makes it read the crew first. */
    private fun reopen(channelId: String?) {
        show(CrewHalf.Chat)
        val known = own.value.space?.channel(channelId)
        if (known != null) open(known) else wanted = channelId
        load()
    }

    private fun load() {
        viewModelScope.launch {
            loading.run {
                val asked = wanted
                when (val answer = crew.load(route.crewId)) {
                    is Outcome.Ok -> land(answer.value, asked)
                    is Outcome.Err ->
                        if (answer.error.closesCrew) close() else own.update { it.copy(error = answer.error.shown()) }
                }
            }
        }
    }

    /** What was on disk, until the server answers. A channel it does not know is not given up on. */
    private fun showStored(space: CrewSpace) {
        val target = if (wanted == null) space.firstChannel else space.channel(wanted)
        own.update { it.copy(space = space) }
        if (target != null) {
            wanted = null
            open(target)
        }
    }

    /** Keeps the open channel, unless another was asked for or it is gone. */
    private fun land(space: CrewSpace, asked: String?) {
        val target = space.channel(wanted)
        // An answer from before the asking may not know the channel yet: the next one will.
        if (target != null || wanted == asked) wanted = null
        own.update { it.copy(space = space, error = null) }
        (target ?: space.channel(channel.id) ?: space.firstChannel)?.let(::open)
    }

    private fun open(target: CrewChannel) {
        channel.show(target.id)
        own.count(target.id) { it.copy(unread = 0, mentions = 0) }
    }

    private fun follow() {
        if (own.value.isGone || following?.isActive == true) return
        following = viewModelScope.launch { crew.follow(route.crewId).collect(::onLive) }
    }

    private fun onLive(event: CrewLiveEvent) {
        when (event) {
            is CrewLiveEvent.Removed -> if (event.isAbout(crew.signedIn.account.value)) close()
            CrewLiveEvent.Channels -> load()
            CrewLiveEvent.Connected,
            CrewLiveEvent.Resync -> {
                load()
                channel.store?.onLive(event)
            }
            is CrewLiveEvent.Posted ->
                if (event.channelId == channel.id) channel.store?.onLive(event)
                else own.count(event.channelId) { it.copy(unread = it.unread + 1) }
            is CrewLiveEvent.Changed -> channel.store?.onLive(event)
        }
    }

    private fun close() {
        own.update { it.copy(isGone = true) }
        notify.close()
        following?.cancel()
    }

    private fun reader() = Reader(crew.signedIn.account.value.orEmpty(), clock.instant().atZone(clock.zone))

    @AssistedFactory
    interface Factory {
        fun create(route: Route.CrewSpace): CrewSpaceViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val HALF = "half"
    }
}

private fun MutableStateFlow<CrewSpaceUiState>.count(channelId: String, change: (CrewChannel) -> CrewChannel) =
    update { now ->
        val channels = now.space?.channels?.map { if (it.id == channelId) change(it) else it }
        now.copy(space = channels?.let { now.space.copy(channels = it) })
    }
