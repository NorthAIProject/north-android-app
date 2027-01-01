package com.fernandocorreia.khepri.feature.crews.ui.chat

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.crews.domain.model.ChannelPlace
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.usecase.ReadChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The pinned messages, newest pin first; null [messages] have not been read yet. */
data class PinsState(val messages: List<CrewMessage>? = null, val error: AppError? = null)

/** A channel's pins, for as long as they are looked at: null when they are not. */
internal class PinnedMessages(private val place: ChannelPlace, private val read: ReadChannel) {
    private val mutable = MutableStateFlow<PinsState?>(null)
    val state: StateFlow<PinsState?> = mutable.asStateFlow()
    private val loading = OneAtATime()

    fun open() {
        mutable.value = PinsState()
    }

    fun close() {
        mutable.value = null
    }

    suspend fun load() {
        if (state.value == null) return
        loading.run {
            val answer = read.pins(place)
            mutable.update { now ->
                when (answer) {
                    is Outcome.Ok -> now?.let { PinsState(answer.value) }
                    is Outcome.Err -> now?.copy(error = answer.error.shown())
                }
            }
        }
    }

    fun drop(which: (CrewMessage) -> Boolean) = mutable.update { it?.copy(messages = it.messages?.filterNot(which)) }
}
