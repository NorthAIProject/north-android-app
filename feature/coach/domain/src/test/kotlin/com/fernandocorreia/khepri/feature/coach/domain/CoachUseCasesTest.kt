package com.fernandocorreia.khepri.feature.coach.domain

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.coach.domain.model.Attachment
import com.fernandocorreia.khepri.feature.coach.domain.model.ChatMessage
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachStreamException
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.PickedFile
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DecideApproval
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ResumeReply
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CoachUseCasesTest {
    private val bus = FakeDataChangeBus()
    private val repository = FakeCoachRepository()
    private val decide = DecideApproval(repository, bus, immediateAccountWrites())
    private val resume = ResumeReply(repository, bus)

    @Test
    fun `an allowed call reloads every screen once, Not Now reloads nothing`() = runTest {
        assertEquals(Outcome.Ok(Unit), decide("c1", "m1", approve = true))
        assertEquals(DataScope.entries, bus.emitted)
        bus.emitted.clear()
        decide("c1", "m1", approve = false)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `an Allow that was cut or answered 409 still reloads, a refused one does not`() = runTest {
        repository.decision = Outcome.Err(AppError.Network(interrupted = true))
        decide("c1", "m1", approve = true)
        repository.decision = Outcome.Err(AppError.Conflict("Already written", null))
        decide("c1", "m1", approve = true)
        assertEquals(DataScope.entries + DataScope.entries, bus.emitted)
        bus.emitted.clear()
        repository.decision = Outcome.Err(AppError.Server(500, "down", null))
        decide("c1", "m1", approve = true)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `the reply after an Allow reloads every screen when it ends, however it ends`() = runTest {
        assertEquals(listOf(CoachEvent.Done("m2")), resume("c1", afterApproval = true).toList())
        assertEquals(DataScope.entries, bus.emitted)
        bus.emitted.clear()
        repository.resumed = flow { throw CoachStreamException(AppError.Network(interrupted = true)) }
        assertThrows<CoachStreamException> { resume("c1", afterApproval = true).toList() }
        assertEquals(DataScope.entries, bus.emitted)
    }

    @Test
    fun `the reply after Not Now reloads nothing`() = runTest {
        resume("c1", afterApproval = false).toList()
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }
}

private class FakeCoachRepository : CoachRepository {
    var decision: Outcome<Unit> = Outcome.Ok(Unit)
    var resumed: Flow<CoachEvent> = flow { emit(CoachEvent.Done("m2")) }

    override val conversations: Flow<Cached<List<ConversationSummary>>?> = emptyFlow()

    override suspend fun refreshConversations(): Outcome<Unit> = Outcome.Ok(Unit)

    override fun thread(id: String): Flow<Cached<ConversationDetail>?> = emptyFlow()

    override suspend fun start(kind: ConversationKind): Outcome<ConversationSummary> = error("unused")

    override suspend fun conversation(id: String, before: String?): Outcome<ConversationDetail> = error("unused")

    override suspend fun delete(id: String): Outcome<Unit> = Outcome.Ok(Unit)

    override fun reply(id: String, text: String, mediaId: String?): Flow<CoachEvent> = emptyFlow()

    override fun resume(id: String): Flow<CoachEvent> = resumed

    override suspend fun decide(id: String, messageId: String, approve: Boolean): Outcome<Unit> = decision

    override suspend fun rate(id: String, messageId: String, helpful: Boolean?): Outcome<ChatMessage> = error("unused")

    override suspend fun upload(id: String, file: PickedFile): Outcome<Attachment> = error("unused")
}
