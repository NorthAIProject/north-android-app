package com.fernandocorreia.khepri.feature.crews.domain

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewInvite
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewName
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewsRepository
import com.fernandocorreia.khepri.feature.crews.domain.usecase.BlockMember
import com.fernandocorreia.khepri.feature.crews.domain.usecase.CreateCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.CrewWrites
import com.fernandocorreia.khepri.feature.crews.domain.usecase.JoinCrew
import com.fernandocorreia.khepri.feature.crews.domain.usecase.LookBehindLink
import com.fernandocorreia.khepri.feature.crews.domain.usecase.RemoveMember
import com.fernandocorreia.khepri.feature.crews.domain.usecase.SetChallenge
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CrewsUseCasesTest {
    private val offline = Outcome.Err(AppError.Network(interrupted = false))
    private val runners = Crew("c1", "Morning runners", 2, "https://kheprios.com/i/c/q8w3n5k2ht")
    private val server = StubCrews()
    private val told = mutableListOf<DataScope>()
    private val bus =
        object : DataChangeBus {
            override val changes = emptyFlow<DataScope>()

            override fun changed(scope: DataScope) {
                told += scope
            }
        }

    private fun TestScope.writes() = CrewWrites(AccountWrites(backgroundScope), bus)

    @Test
    fun `what changes a crew tells the crews' screens, and a block tells Friends`() = runTest {
        CreateCrew(server, writes())("  Morning runners ")
        assertEquals("Morning runners", server.named)
        JoinCrew(server, writes())("q8w3n5k2ht")
        RemoveMember(server, writes())("c1", "u2")
        SetChallenge(server, writes())("c1", null)
        assertEquals(List(4) { DataScope.Crews }, told)
        BlockMember(server, writes())("u2")
        assertEquals(DataScope.Social, told.last())
    }

    @Test
    fun `a refused change tells nobody`() = runTest {
        server.write = offline
        RemoveMember(server, writes())("c1", "u2")
        assertEquals(emptyList<DataScope>(), told)
    }

    @Test
    fun `a link knows whether you are in its crew already`() = runTest {
        assertEquals(Outcome.Ok(CrewInvite(runners, isMember = false)), LookBehindLink(server)("q8w3n5k2ht"))
        server.mine = Outcome.Ok(listOf(runners))
        assertEquals(Outcome.Ok(CrewInvite(runners, isMember = true)), LookBehindLink(server)("q8w3n5k2ht"))
        server.mine = offline
        assertEquals(Outcome.Ok(CrewInvite(runners, isMember = false)), LookBehindLink(server)("q8w3n5k2ht"))
        server.behind = offline
        assertEquals(offline, LookBehindLink(server)("q8w3n5k2ht"))
    }

    @Test
    fun `a name is cut at forty characters, and an emoji is one`() {
        val name = "a".repeat(39)
        assertEquals(name + "b", CrewName.capped(name + "bc"))
        assertEquals(name + "🔥", CrewName.capped(name + "🔥🔥"))
        assertEquals("Leg day", CrewName.capped("Leg day"))
    }

    private inner class StubCrews : CrewsRepository {
        var mine: Outcome<List<Crew>> = Outcome.Ok(emptyList())
        var behind: Outcome<Crew> = Outcome.Ok(runners)
        var write: Outcome<Unit> = Outcome.Ok(Unit)
        var named: String? = null

        override fun observe() = emptyFlow<Cached<List<Crew>>?>()

        override suspend fun crews() = mine

        override suspend fun create(name: String): Outcome<Crew> {
            named = name
            return Outcome.Ok(runners)
        }

        override suspend fun preview(code: String) = behind

        override suspend fun join(code: String): Outcome<Crew> = Outcome.Ok(runners)

        override suspend fun board(crewId: String): Outcome<CrewBoard> = offline

        override suspend fun remove(crewId: String, memberId: String) = write

        override suspend fun setChallenge(crewId: String, challenge: Challenge?) = write

        override suspend fun block(personId: String) = write
    }
}
