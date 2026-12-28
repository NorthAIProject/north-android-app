package com.fernandocorreia.khepri.feature.friends.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.AwardsPage
import com.fernandocorreia.khepri.feature.friends.domain.model.PersonAwards
import com.fernandocorreia.khepri.feature.friends.domain.repository.AwardsRepository
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Your awards. When what is new cannot be read, nothing is marked new. */
class LoadAwards @Inject constructor(private val repository: AwardsRepository) {
    suspend operator fun invoke(): Outcome<AwardsPage> = coroutineScope {
        val unseen = async { repository.unseen() }
        when (val awards = repository.awards()) {
            is Outcome.Ok -> {
                val fresh = (unseen.await() as? Outcome.Ok)?.value.orEmpty()
                Outcome.Ok(AwardsPage(awards.value, fresh.mapTo(mutableSetOf()) { it.id }))
            }
            is Outcome.Err -> awards.also { unseen.cancel() }
        }
    }
}

class LoadPersonAwards @Inject constructor(private val repository: AwardsRepository) {
    suspend operator fun invoke(handle: String): Outcome<PersonAwards> = repository.awardsOf(handle)
}
