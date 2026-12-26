package com.fernandocorreia.khepri.feature.friends.domain

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.FeedItem
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.model.SocialOverview
import com.fernandocorreia.khepri.feature.friends.domain.repository.SocialRepository
import com.fernandocorreia.khepri.feature.friends.domain.usecase.ChangeConnection
import com.fernandocorreia.khepri.feature.friends.domain.usecase.JoinBoard
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SetFeedKudos
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SetHandle
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SetSharing
import com.fernandocorreia.khepri.feature.friends.domain.usecase.SocialWrites
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FriendsUseCasesTest {
    private val server = RecordingSocial()
    private val told = mutableListOf<DataScope>()
    private val bus =
        object : DataChangeBus {
            override val changes = emptyFlow<DataScope>()

            override fun changed(scope: DataScope) {
                told += scope
            }
        }
    private val none = Sharing(training = false, streaks = false, goals = false, xp = false)

    private fun TestScope.writes() = SocialWrites(AccountWrites(backgroundScope), bus)

    @Test
    fun `a change of a connection tells the other screens, and a refused one does not`() = runTest {
        ChangeConnection(server, writes())("a1", ConnectionChange.Block)
        assertEquals(listOf(DataScope.Social), told)
        server.refusal = AppError.Network(interrupted = false)
        SetHandle(server, writes())("ana")
        assertEquals(listOf(DataScope.Social), told)
    }

    @Test
    fun `joining a board turns on its switch over what the server has now`() = runTest {
        server.kept = none.copy(goals = true)
        JoinBoard(server, writes())(Board.Streak)
        assertEquals(none.copy(goals = true, streaks = true), server.kept)
    }

    @Test
    fun `two quick flips end on the last`() = runTest {
        var wish = none.copy(training = true)
        server.onSave = { wish = wish.copy(goals = true) }
        val settled = SetSharing(server, AccountWrites(backgroundScope), bus)({ wish })
        assertEquals(none.copy(training = true, goals = true), settled.kept)
        assertEquals(settled.kept, server.kept)
    }

    @Test
    fun `kudos reload nothing`() = runTest {
        SetFeedKudos(server, AccountWrites(backgroundScope))("d1") { true }
        assertEquals(emptyList<DataScope>(), told)
    }
}

private class RecordingSocial : SocialRepository {
    var kept = Sharing(training = false, streaks = false, goals = false)
    var refusal: AppError? = null
    var onSave: () -> Unit = {}

    private fun <T> answer(value: T): Outcome<T> = refusal?.let { Outcome.Err(it) } ?: Outcome.Ok(value)

    override suspend fun overview(): Outcome<SocialOverview> = error("not asked")

    override suspend fun setHandle(handle: String) = answer(handle)

    override suspend fun follow(handle: String) = answer(Unit)

    override suspend fun change(personId: String, change: ConnectionChange) = answer(Unit)

    override suspend fun redeem(code: String) = answer(true)

    override suspend fun sharing() = answer(kept)

    override suspend fun setSharing(sharing: Sharing): Outcome<Unit> {
        kept = sharing
        onSave()
        return answer(Unit)
    }

    override suspend fun feed(): Outcome<List<FeedItem>> = error("not asked")

    override suspend fun kudos(id: String, given: Boolean) = answer(Unit)
}
