package com.fernandocorreia.khepri.feature.crews.ui.space

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.feature.crews.domain.model.ChannelPlace
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelStore
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.job

/**
 * The one channel of a crew that is open. Which it is, and what is being written in each, survive the end of the
 * process in [saved].
 */
internal class OpenChannel(
    private val crewId: String,
    private val stores: ChannelStore.Factory,
    private val saved: SavedStateHandle,
    private val parent: CoroutineScope,
    /** The channel itself was not found. */
    private val onMissing: () -> Unit,
) {
    private var scope: CoroutineScope? = null
    private val open = MutableStateFlow<ChannelStore?>(null)
    val store: ChannelStore?
        get() = open.value

    val id: String?
        get() = store?.place?.channelId

    /** The one that was open before the process ended. */
    val lastId: String?
        get() = saved[CHANNEL]

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<ChannelUiState?> = open.flatMapLatest { it?.state ?: flowOf(null) }

    fun show(channelId: String) {
        if (channelId == id) return
        scope?.cancel()
        val mine = CoroutineScope(parent.coroutineContext + SupervisorJob(parent.coroutineContext.job))
        scope = mine
        val store = stores.create(ChannelPlace(crewId, channelId), saved["$DRAFT$channelId"] ?: "", mine)
        saved[CHANNEL] = channelId
        // The words of a message being edited are no draft: sent later they would be a second message.
        store.state
            .map { it.composer }
            .distinctUntilChanged()
            .onEach { if (it.editing == null) saved["$DRAFT$channelId"] = it.draft }
            .launchIn(mine)
        store.state
            .map { it.feed.error is AppError.NotFound }
            .distinctUntilChanged()
            .onEach { isMissing -> if (isMissing) onMissing() }
            .launchIn(mine)
        open.value = store
    }

    private companion object {
        const val CHANNEL = "channel"
        const val DRAFT = "draft:"
    }
}
