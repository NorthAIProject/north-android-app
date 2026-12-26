package com.fernandocorreia.khepri.feature.friends.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.Settled
import com.fernandocorreia.khepri.core.common.settle
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.FeedItem
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.model.SocialOverview
import com.fernandocorreia.khepri.feature.friends.domain.repository.SocialRepository
import javax.inject.Inject

class LoadOverview @Inject constructor(private val repository: SocialRepository) {
    suspend operator fun invoke(): Outcome<SocialOverview> = repository.overview()
}

class LoadFeed @Inject constructor(private val repository: SocialRepository) {
    suspend operator fun invoke(): Outcome<List<FeedItem>> = repository.feed()
}

class LoadSharing @Inject constructor(private val repository: SocialRepository) {
    suspend operator fun invoke(): Outcome<Sharing> = repository.sharing()
}

/** Runs a change of who is connected, or how, so it outlives the screen, and tells the other screens. */
class SocialWrites @Inject constructor(private val writes: AccountWrites, private val bus: DataChangeBus) {
    suspend operator fun <T> invoke(write: suspend () -> Outcome<T>): Outcome<T> = writes.run {
        write().also { if (it is Outcome.Ok) bus.changed(DataScope.Social) }
    }
}

class SetHandle @Inject constructor(private val repository: SocialRepository, private val write: SocialWrites) {
    suspend operator fun invoke(handle: String): Outcome<String> = write { repository.setHandle(handle.trim()) }
}

class Follow @Inject constructor(private val repository: SocialRepository, private val write: SocialWrites) {
    suspend operator fun invoke(handle: String): Outcome<Unit> = write { repository.follow(handle.trim()) }
}

class ChangeConnection @Inject constructor(private val repository: SocialRepository, private val write: SocialWrites) {
    suspend operator fun invoke(personId: String, change: ConnectionChange): Outcome<Unit> = write {
        repository.change(personId, change)
    }
}

class RedeemInvite @Inject constructor(private val repository: SocialRepository, private val write: SocialWrites) {
    suspend operator fun invoke(code: String): Outcome<Boolean> = write { repository.redeem(code) }
}

/** Saves what followers see, ending on the last [wish][invoke] when switches flip faster than they are saved. */
class SetSharing
@Inject
constructor(
    private val repository: SocialRepository,
    private val writes: AccountWrites,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(wish: () -> Sharing): Settled<Sharing> =
        writes.settle(wish) { sharing ->
            repository.setSharing(sharing).also { if (it is Outcome.Ok) bus.changed(DataScope.Social) }
        }
}

/** Shares with followers what a board ranks, so they see you on it, and changes nothing else they see. */
class JoinBoard @Inject constructor(private val repository: SocialRepository, private val write: SocialWrites) {
    suspend operator fun invoke(board: Board): Outcome<Unit> = write {
        when (val sharing = repository.sharing()) {
            is Outcome.Ok -> repository.setSharing(sharing.value.with(board.needs, shared = true))
            is Outcome.Err -> sharing
        }
    }
}

/** Gives a moment kudos or takes them back, ending on the last wish. No other screen shows them: nothing reloads. */
class SetFeedKudos @Inject constructor(private val repository: SocialRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String, wish: () -> Boolean): Settled<Boolean> =
        writes.settle(wish) { repository.kudos(id, it) }
}
