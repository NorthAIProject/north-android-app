package com.fernandocorreia.khepri.feature.friends.ui

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.FeedItem
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.model.SocialOverview
import com.fernandocorreia.khepri.feature.friends.domain.repository.SocialRepository
import com.fernandocorreia.khepri.feature.friends.ui.friends.previewFeed
import com.fernandocorreia.khepri.feature.friends.ui.friends.previewOverview
import com.fernandocorreia.khepri.feature.friends.ui.friends.previewSharing
import kotlinx.coroutines.CompletableDeferred

/** The server's side of Friends. It keeps what it is given, unless [refusal] says no. */
class FakeSocial : SocialRepository {
    val asked = mutableListOf<String>()
    var people: Outcome<SocialOverview> = Outcome.Ok(previewOverview)
    var moments: Outcome<List<FeedItem>> = Outcome.Ok(previewFeed)
    var shared: Outcome<Sharing> = Outcome.Ok(previewSharing)

    /** Why writes are refused. */
    var refusal: AppError? = null
    var connects = true

    /** When set, a write waits for it. */
    var gate: CompletableDeferred<Unit>? = null

    /** When set, a read has its answer and waits for this before giving it. */
    var readGate: CompletableDeferred<Unit>? = null

    val reads: Int
        get() = asked.count { it == "overview" }

    private suspend fun <T> read(name: String, answer: () -> Outcome<T>): Outcome<T> {
        asked += name
        return answer().also { readGate?.await() }
    }

    private suspend fun <T> write(name: String, value: T, keep: () -> Unit = {}): Outcome<T> {
        asked += name
        gate?.await()
        refusal?.let {
            return Outcome.Err(it)
        }
        keep()
        return Outcome.Ok(value)
    }

    override suspend fun overview() = read("overview") { people }

    override suspend fun setHandle(handle: String): Outcome<String> {
        val kept = handle.removePrefix("@").lowercase()
        return write("handle $handle", kept) { people = Outcome.Ok(previewOverview.copy(handle = kept)) }
    }

    override suspend fun follow(handle: String) = write("follow $handle", Unit)

    override suspend fun change(personId: String, change: ConnectionChange) = write("$change $personId", Unit)

    override suspend fun redeem(code: String) = write("redeem $code", connects)

    override suspend fun sharing() = read("sharing") { shared }

    override suspend fun setSharing(sharing: Sharing) = write("share", Unit) { shared = Outcome.Ok(sharing) }

    override suspend fun feed() = read("feed") { moments }

    override suspend fun kudos(id: String, given: Boolean) =
        write("kudos $id $given", Unit) {
            val items = (moments as Outcome.Ok).value
            moments = Outcome.Ok(items.map { if (it.id == id) it.withKudos(given) else it })
        }
}
