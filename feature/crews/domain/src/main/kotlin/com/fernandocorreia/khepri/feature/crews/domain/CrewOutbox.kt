package com.fernandocorreia.khepri.feature.crews.domain

import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.crews.domain.model.ChannelPlace
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.NewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.Outgoing
import com.fernandocorreia.khepri.feature.crews.domain.model.SendProgress
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewMessagesRepository
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * What you wrote to your crews and is not in its channel yet. It belongs to the account, not to the page: leaving a
 * channel neither cuts a send nor loses one that failed. Kept in memory only, and emptied at sign-out. The messages of
 * one channel go one at a time, in the order they were written.
 */
@Singleton
class CrewOutbox
@Inject
constructor(private val repository: CrewMessagesRepository, @AccountScope private val account: CoroutineScope) :
    SignOutCleaner {
    private val held = MutableStateFlow<Map<ChannelPlace, List<Outgoing>>>(emptyMap())
    private val queues = ConcurrentHashMap<ChannelPlace, Mutex>()

    fun of(place: ChannelPlace): Flow<List<Outgoing>> = held.map { it[place].orEmpty() }.distinctUntilChanged()

    fun post(place: ChannelPlace, body: String, replyToId: String?) {
        val item = Outgoing(UUID.randomUUID().toString(), body, replyToId, SendProgress.Sending)
        held.update { it + (place to it[place].orEmpty() + item) }
        attempt(place, item)
    }

    fun retry(place: ChannelPlace, id: String) {
        val item = held.value[place].orEmpty().firstOrNull { it.id == id && it.progress is SendProgress.Failed }
        if (item != null) attempt(place, item)
    }

    /** Gives up on a failed one, such as one the server keeps refusing. */
    fun discard(place: ChannelPlace, id: String) = drop(place) { it.id == id && it.progress is SendProgress.Failed }

    /** The channel shows them: they are nobody's to send any more. */
    fun taken(place: ChannelPlace, ids: Set<String>) = drop(place) { it.id in ids && it.progress is SendProgress.Sent }

    /** Accepts the crew rules, once for every crew, and sends what they held back. */
    suspend fun acceptRules(): Outcome<Unit> =
        repository.acceptTerms().also { answer ->
            if (answer is Outcome.Ok) {
                held.value.forEach { (place, items) ->
                    items.filter { it.progress == SendProgress.NeedsRules }.forEach { attempt(place, it) }
                }
            }
        }

    override suspend fun afterLogout(reason: SignOutReason) {
        held.value = emptyMap()
    }

    /** Begun at once, so messages line up in the order they were written. */
    private fun attempt(place: ChannelPlace, item: Outgoing) {
        mark(place, item.id, SendProgress.Sending)
        account.launch(start = CoroutineStart.UNDISPATCHED) {
            queues.getOrPut(place, ::Mutex).withLock {
                val message = NewMessage(item.id, item.body, item.replyToId)
                mark(place, item.id, repository.send(place.crewId, place.channelId, message).toProgress())
            }
        }
    }

    private fun mark(place: ChannelPlace, id: String, progress: SendProgress) =
        change(place) { items -> items.map { if (it.id == id) it.copy(progress = progress) else it } }

    private fun drop(place: ChannelPlace, which: (Outgoing) -> Boolean) = change(place) { it.filterNot(which) }

    private fun change(place: ChannelPlace, how: (List<Outgoing>) -> List<Outgoing>) = held.update { all ->
        all[place]?.let { all + (place to how(it)) } ?: all
    }
}

private fun Outcome<CrewMessage>.toProgress(): SendProgress =
    when (this) {
        is Outcome.Ok -> SendProgress.Sent(value)
        is Outcome.Err ->
            if ((error as? AppError.Refused)?.code == CrewMessagesRepository.TERMS_REQUIRED) SendProgress.NeedsRules
            else SendProgress.Failed(error)
    }
