package com.fernandocorreia.khepri.feature.crews.ui

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.CrewUnread
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.UnreadCounts
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewsRepository
import com.fernandocorreia.khepri.feature.crews.ui.components.previewBoard
import com.fernandocorreia.khepri.feature.crews.ui.components.previewCrew
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

class FakeNavigator : Navigator {
    val opened = mutableListOf<AppDestination>()
    val closed = mutableListOf<Route>()

    override fun open(destination: AppDestination) {
        opened += destination
    }

    override fun open(link: String): Boolean = true

    override fun push(route: Route) = Unit

    override fun pop() = Unit

    override fun close(route: Route) {
        closed += route
    }

    override fun popToRoot() = Unit

    override fun select(tab: AppTab) = Unit
}

class FakeLinks(vararg waiting: AppDestination) : PendingLinks {
    val kept = waiting.toMutableList()

    override suspend fun put(destination: AppDestination) {
        // One of each kind, as the real store.
        kept.removeAll { it::class == destination::class }
        kept += destination
    }

    override suspend fun waiting(): List<AppDestination> = kept.toList()

    override suspend fun remove(destination: AppDestination) {
        kept -= destination
    }
}

class FakeSession(id: String?) : SignedInState {
    override val account = MutableStateFlow(id)
}

/** What the badges show, and how often the server was asked. */
class FakeUnread : CrewUnread {
    override val counts = MutableStateFlow(UnreadCounts())
    var asked = 0

    override fun refresh() {
        asked++
    }
}

/** A server with one crew. [refusal] answers every change, [gate] holds it back, and [asked] is what was sent. */
class FakeCrews : CrewsRepository {
    var crews: Outcome<List<Crew>> = Outcome.Ok(listOf(previewCrew))
    var behind: Outcome<Crew> = Outcome.Ok(previewCrew)
    var board: Outcome<CrewBoard> = Outcome.Ok(previewBoard)
    var refusal: AppError? = null

    /** A new crew is made even when its answer is [refusal]: the answer was lost. */
    var makesAnyway = false
    var gate: CompletableDeferred<Unit>? = null

    /** Holds back what is behind a link. */
    var readGate: CompletableDeferred<Unit>? = null
    val asked = mutableListOf<String>()
    var reads = 0

    private suspend fun <T> change(what: String, value: T): Outcome<T> {
        asked += what
        gate?.await()
        return refusal?.let { Outcome.Err(it) } ?: Outcome.Ok(value)
    }

    /** The list on disk. */
    val kept = MutableStateFlow<Cached<List<Crew>>?>(null)

    override fun observe() = kept

    override suspend fun crews() = crews.also {
        reads++
        if (it is Outcome.Ok) kept.value = Cached(it.value, Instant.EPOCH)
    }

    override suspend fun create(name: String) =
        change("create $name", previewCrew.copy(name = name)).also {
            if (makesAnyway) crews = Outcome.Ok(listOf(previewCrew, previewCrew.copy(id = "c9", name = name)))
        }

    override suspend fun preview(code: String): Outcome<Crew> {
        readGate?.await()
        return behind
    }

    override suspend fun join(code: String) = change("join $code", previewCrew)

    override suspend fun board(crewId: String) = board.also { reads++ }

    override suspend fun remove(crewId: String, memberId: String) = change("remove $memberId", Unit)

    override suspend fun setChallenge(crewId: String, challenge: Challenge?) = change("challenge $challenge", Unit)

    override suspend fun block(personId: String) = change("block $personId", Unit)
}
