package com.fernandocorreia.khepri.feature.today.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.Settled
import com.fernandocorreia.khepri.core.common.settle
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPosts
import com.fernandocorreia.khepri.feature.today.domain.repository.DailyPostRepository
import javax.inject.Inject

class LoadDailyPosts @Inject constructor(private val repository: DailyPostRepository) {
    suspend operator fun invoke(): Outcome<DailyPosts> = repository.posts()
}

/** Gives a post kudos or takes them back, ending on the last [wish]. No other screen shows them: nothing reloads. */
class SetPostKudos @Inject constructor(private val repository: DailyPostRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String, wish: () -> Boolean): Settled<Boolean> =
        writes.settle(wish) { repository.kudos(id, it) }
}
