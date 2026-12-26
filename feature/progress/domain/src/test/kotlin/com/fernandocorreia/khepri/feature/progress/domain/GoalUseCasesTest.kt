package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.progress.domain.model.Goal
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalChange
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalStatus
import com.fernandocorreia.khepri.feature.progress.domain.repository.GoalRepository
import com.fernandocorreia.khepri.feature.progress.domain.usecase.ChangeGoal
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteGoal
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SaveGoal
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GoalUseCasesTest {
    private val detail =
        GoalDetail(
            Goal("g1", "Run", "fitness", GoalStatus.Active),
            "",
            "",
            milestones = emptyList(),
            notes = emptyList(),
        )
    private val offline = AppError.Network(interrupted = false)

    private inner class Repository(private val write: Outcome<Unit> = Outcome.Ok(Unit)) : GoalRepository {
        val asked = mutableListOf<String>()
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun goals() = Outcome.Ok(listOf(detail.goal))

        override suspend fun goal(id: String) = Outcome.Ok(detail)

        override suspend fun create(draft: GoalDraft) = write.also { asked += "create $draft" }

        override suspend fun update(id: String, draft: GoalDraft) = write.also { asked += "update $id $draft" }

        override suspend fun change(id: String, change: GoalChange): Outcome<Unit> {
            asked += "change $id $change"
            gate?.await()
            return write
        }

        override suspend fun delete(id: String) = write.also { asked += "delete $id" }
    }

    private val bus = FakeDataChangeBus()
    private val writes = immediateAccountWrites()

    @Test
    fun `a goal is created or written over with its words trimmed, and told once`() = runTest {
        val repository = Repository()
        val save = SaveGoal(repository, bus, writes)
        assertEquals(Outcome.Ok(Unit), save(null, GoalDraft(" Run ", " why ", " how ")))
        assertEquals(Outcome.Ok(Unit), save("g1", GoalDraft("Run")))
        assertEquals(
            listOf("create ${GoalDraft("Run", "why", "how")}", "update g1 ${GoalDraft("Run")}"),
            repository.asked,
        )
        assertEquals(listOf(DataScope.Goals, DataScope.Goals), bus.emitted)
    }

    @Test
    fun `changes go one after another, each told once it is made`() = runTest {
        val repository = Repository().apply { gate = CompletableDeferred() }
        val changeGoal = ChangeGoal(repository, bus, writes)
        val changes = listOf(GoalChange.MarkMilestone("m1", done = true), GoalChange.MarkMilestone("m1", done = false))
        val answers = changes.map { async { changeGoal("g1", it) } }
        runCurrent()
        assertEquals(listOf("change g1 ${changes.first()}"), repository.asked)
        assertEquals(emptyList<DataScope>(), bus.emitted)
        repository.gate?.complete(Unit)
        assertEquals(List(2) { Outcome.Ok(Unit) }, answers.awaitAll())
        assertEquals(changes.map { "change g1 $it" }, repository.asked)
        assertEquals(List(2) { DataScope.Goals }, bus.emitted)
    }

    @Test
    fun `what the server refuses is not told to other screens`() = runTest {
        val repository = Repository(write = Outcome.Err(offline))
        assertEquals(Outcome.Err(offline), SaveGoal(repository, bus, writes)(null, GoalDraft("Run")))
        assertEquals(Outcome.Err(offline), ChangeGoal(repository, bus, writes)("g1", GoalChange.DeleteMilestone("m1")))
        assertEquals(Outcome.Err(offline), DeleteGoal(repository, bus, writes)("g1"))
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }
}
