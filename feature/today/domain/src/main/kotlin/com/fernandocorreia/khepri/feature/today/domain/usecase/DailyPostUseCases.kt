package com.fernandocorreia.khepri.feature.today.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPosts
import com.fernandocorreia.khepri.feature.today.domain.repository.DailyPostRepository
import javax.inject.Inject

class LoadDailyPosts @Inject constructor(private val repository: DailyPostRepository) {
    suspend operator fun invoke(): Outcome<DailyPosts> = repository.posts()
}

/** What the server was left with: [kept] is the last kudos it took, null if none, and [error] why it stopped. */
data class KudosAnswer(val kept: Boolean?, val error: AppError?)

/**
 * Gives a post kudos or takes them back, one request at a time, until the server has the last [wish]. All of it
 * outlives the screen, so leaving after two quick taps still ends on the second. No other screen shows kudos: nothing
 * reloads.
 */
class SetPostKudos @Inject constructor(private val repository: DailyPostRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String, wish: () -> Boolean): KudosAnswer {
        val answer = writes.run { Outcome.Ok(settle(id, wish)) }
        return when (answer) {
            is Outcome.Ok -> answer.value
            is Outcome.Err -> KudosAnswer(kept = null, answer.error)
        }
    }

    private suspend fun settle(id: String, wish: () -> Boolean): KudosAnswer {
        var kept: Boolean? = null
        var error: AppError? = null
        while (error == null && kept != wish()) {
            val sent = wish()
            when (val answer = repository.kudos(id, sent)) {
                is Outcome.Ok -> kept = sent
                is Outcome.Err -> error = answer.error
            }
        }
        return KudosAnswer(kept, error)
    }
}
