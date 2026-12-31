package com.fernandocorreia.khepri.feature.crews.data.repository

import com.fernandocorreia.khepri.core.api.model.CrewListDto
import com.fernandocorreia.khepri.core.api.model.CrewMessagePageDto
import com.fernandocorreia.khepri.core.api.model.CrewSpaceDto
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Prune
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.crews.data.remote.toCrew
import com.fernandocorreia.khepri.feature.crews.data.remote.toPage
import com.fernandocorreia.khepri.feature.crews.data.remote.toSpace
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.model.MessagePage
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.Response

/**
 * The crews on disk, to be read without a network: the list, each opened crew and the newest page of each opened
 * channel. What you hid never comes back from here: every crew and page goes when you report a message or block
 * somebody, wherever you did it, and a crew's go when you are no longer in it. The list hides nothing and stays.
 */
@Singleton
internal class CrewPages
@Inject
constructor(
    private val snapshots: AccountSnapshots,
    private val unread: CrewUnreadCounts,
    bus: DataChangeBus,
    @ApplicationScope scope: CoroutineScope,
) : SignOutCleaner {
    /** A write and a [forget] never cross. */
    private val disk = Mutex()

    /** How often something was forgotten: an answer asked for before the last time may hold what was hidden. */
    private var forgotten = 0

    init {
        // A block announces itself so, from Friends as from a crew.
        scope.launch { bus.reloads(DataScope.Social).collect { forgetAll() } }
    }

    fun <D, T> observe(snapshot: Snapshot<D, T>): Flow<Cached<T>?> = snapshots.observe(snapshot)

    suspend fun <D, T> stored(snapshot: Snapshot<D, T>): T? = observe(snapshot).first()?.value

    /** What the server answers, kept as [snapshot]. A disk that cannot keep it does not lose the answer. */
    suspend fun <D : Any, T> ask(
        snapshot: Snapshot<D, T>,
        prune: (T) -> Prune? = { null },
        call: suspend () -> Response<D>,
    ): Outcome<T> {
        val before = mark()
        val answer = apiCall(map = { it to snapshot.map(it) }, call)
        if (answer is Outcome.Ok) {
            val (body, value) = answer.value
            disk.withLock {
                if (before == forgotten) {
                    snapshots.refresh(snapshot, fetch = { Outcome.Ok(body) }, prune = prune(value))
                }
            }
        }
        return answer.map { it.second }
    }

    /** Taken before a question whose answer is to [revise] something. */
    suspend fun mark(): Int = disk.withLock { forgotten }

    /**
     * Changes what is kept as [snapshot], if anything is and nothing was forgotten since [mark]. [how] answers null to
     * leave it.
     */
    suspend fun <D : Any, T> revise(snapshot: Snapshot<D, T>, mark: Int, how: (D) -> D?) = disk.withLock {
        val kept = if (mark == forgotten) stored(Snapshot(snapshot.key, snapshot.serializer) { it }) else null
        val revised = kept?.let(how)
        if (revised != null) snapshots.refresh(snapshot, fetch = { Outcome.Ok(revised) })
    }

    /** The database empties itself; an answer still on its way is not kept for whoever signs in next. */
    override suspend fun afterLogout(reason: SignOutReason) {
        disk.withLock { forgotten++ }
    }

    suspend fun forgetAll() = forget(ALL)

    /** A message of yours in the crew is gone. */
    suspend fun forgetMessages(crewId: String) = forget(channels(crewId))

    /** You are no longer in the crew: neither its pages nor its count stay. */
    suspend fun leave(crewId: String) {
        unread.forget(crewId)
        forget(crew(crewId))
    }

    private suspend fun forget(prefix: String) =
        withContext(NonCancellable) {
            disk.withLock {
                forgotten++
                snapshots.forget(prefix)
            }
        }

    companion object {
        private const val ALL = "crews/"

        private fun crew(crewId: String) = "$ALL${crewId.lowercase()}/"

        private fun channels(crewId: String) = "${crew(crewId)}channels/"

        val LIST: Snapshot<CrewListDto, List<Crew>> =
            Snapshot("crew-list", CrewListDto.serializer()) { list -> list.crews.map { it.toCrew() } }

        fun space(crewId: String): Snapshot<CrewSpaceDto, CrewSpace> =
            Snapshot("${crew(crewId)}space", CrewSpaceDto.serializer()) { it.toSpace() }

        fun channel(crewId: String, channelId: String): Snapshot<CrewMessagePageDto, MessagePage> =
            Snapshot("${channels(crewId)}${channelId.lowercase()}", CrewMessagePageDto.serializer()) { it.toPage() }

        /** The pages of channels [space] no longer has go. */
        fun channelsOf(space: CrewSpace): Prune =
            Prune(channels(space.crew.id), space.channels.mapTo(mutableSetOf()) { channel(space.crew.id, it.id).key })
    }
}
