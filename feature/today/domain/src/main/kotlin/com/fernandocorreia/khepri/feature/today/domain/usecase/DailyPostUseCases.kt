package com.fernandocorreia.khepri.feature.today.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPosts
import com.fernandocorreia.khepri.feature.today.domain.repository.DailyPostRepository
import javax.inject.Inject

class LoadDailyPosts @Inject constructor(private val repository: DailyPostRepository) {
    suspend operator fun invoke(): Outcome<DailyPosts> = repository.posts()
}

/** Gives a post kudos or takes them back. No other screen shows them, so nothing reloads. */
class SetPostKudos @Inject constructor(private val repository: DailyPostRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String, given: Boolean): Outcome<Unit> = writes.run { repository.kudos(id, given) }
}
