package com.fernandocorreia.khepri.feature.checkins.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.checkins.domain.model.Inbox
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxFiling
import com.fernandocorreia.khepri.feature.checkins.domain.repository.InboxRepository
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.FileInboxItem
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FileInboxItemTest {
    private val bus = FakeDataChangeBus()
    private var answer: Outcome<Unit> = Outcome.Ok(Unit)
    private val repository =
        object : InboxRepository {
            override suspend fun inbox(): Outcome<Inbox> = error("not asked")

            override suspend fun add(text: String): Outcome<Unit> = error("not asked")

            override suspend fun file(id: String, filing: InboxFiling): Outcome<Unit> = answer

            override suspend fun dismiss(id: String): Outcome<Unit> = error("not asked")
        }
    private val file = FileInboxItem(repository, bus, immediateAccountWrites())

    @Test
    fun `where an item was filed is shown anew, and nothing when it was not`() = runTest {
        listOf(InboxFiling.Goal("g"), InboxFiling.Knowledge(), InboxFiling.Journal).forEach { file("1", it) }
        assertEquals(listOf(DataScope.Goals, DataScope.Knowledge, DataScope.Journal), bus.emitted)

        answer = Outcome.Err(AppError.Network(interrupted = false))
        file("1", InboxFiling.Journal)
        assertEquals(3, bus.emitted.size)
    }
}
