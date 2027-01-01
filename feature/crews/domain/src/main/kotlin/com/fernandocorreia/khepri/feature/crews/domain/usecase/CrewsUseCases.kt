package com.fernandocorreia.khepri.feature.crews.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewInvite
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewsRepository
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

class LoadCrews @Inject constructor(private val repository: CrewsRepository) {
    suspend operator fun invoke(): Outcome<List<Crew>> = repository.crews()

    fun observe(): Flow<Cached<List<Crew>>?> = repository.observe()
}

class LoadCrewBoard @Inject constructor(private val repository: CrewsRepository) {
    suspend operator fun invoke(crewId: String): Outcome<CrewBoard> = repository.board(crewId)
}

/** Looks behind a join link without joining. When your own crews cannot be read, it asks as if you were not in it. */
class LookBehindLink @Inject constructor(private val repository: CrewsRepository) {
    suspend operator fun invoke(code: String): Outcome<CrewInvite> = coroutineScope {
        val mine = async { repository.crews() }
        when (val crew = repository.preview(code)) {
            is Outcome.Ok -> {
                val ids = (mine.await() as? Outcome.Ok)?.value.orEmpty().map(Crew::id)
                Outcome.Ok(CrewInvite(crew.value, isMember = crew.value.id in ids))
            }
            is Outcome.Err -> crew.also { mine.cancel() }
        }
    }
}

/** Runs a change to a crew so it outlives the screen, and tells the other screens. */
class CrewWrites @Inject constructor(private val writes: AccountWrites, private val bus: DataChangeBus) {
    suspend operator fun <T> invoke(
        scope: DataScope = DataScope.Crews,
        write: suspend () -> Outcome<T>,
    ): Outcome<T> = writes.run { write().also { if (it is Outcome.Ok) bus.changed(scope) } }
}

class CreateCrew @Inject constructor(private val repository: CrewsRepository, private val write: CrewWrites) {
    suspend operator fun invoke(name: String): Outcome<Crew> = write { repository.create(name.trim()) }
}

class JoinCrew @Inject constructor(private val repository: CrewsRepository, private val write: CrewWrites) {
    suspend operator fun invoke(code: String): Outcome<Crew> = write { repository.join(code) }
}

/** Takes a member out, or you when it is your own id. */
class RemoveMember @Inject constructor(private val repository: CrewsRepository, private val write: CrewWrites) {
    suspend operator fun invoke(crewId: String, memberId: String): Outcome<Unit> = write {
        repository.remove(crewId, memberId)
    }
}

class SetChallenge @Inject constructor(private val repository: CrewsRepository, private val write: CrewWrites) {
    suspend operator fun invoke(crewId: String, challenge: Challenge?): Outcome<Unit> = write {
        repository.setChallenge(crewId, challenge)
    }
}

/** Friends lists the people you blocked, so it is the one to hear of it. */
class BlockMember @Inject constructor(private val repository: CrewsRepository, private val write: CrewWrites) {
    suspend operator fun invoke(personId: String): Outcome<Unit> =
        write(DataScope.Social) { repository.block(personId) }
}
