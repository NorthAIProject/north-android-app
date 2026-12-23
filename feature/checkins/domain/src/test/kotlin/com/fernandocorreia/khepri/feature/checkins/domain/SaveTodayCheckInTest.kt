package com.fernandocorreia.khepri.feature.checkins.domain

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInReply
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.repository.CheckInRepository
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.DeleteCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.SaveTodayCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.UpdateCheckIn
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SaveTodayCheckInTest {
    private val bus = FakeDataChangeBus()
    private val repository = FakeCheckInRepository()
    private val form = CheckInForm(4, 3, null, null, emptyList(), null, "", "", "")

    @Test
    fun `a saved check-in reloads the day once`() = runTest {
        assertEquals(Outcome.Ok(saved), SaveTodayCheckIn(repository, bus, immediateAccountWrites())(form))
        assertEquals(listOf(form), repository.saves)
        assertEquals(listOf(DataScope.Day), bus.emitted)
    }

    @Test
    fun `a save whose sheet closes while it runs still files and reloads the day`() = runTest {
        val account = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        repository.gate = CompletableDeferred()
        val sheet = launch { SaveTodayCheckIn(repository, bus, AccountWrites(account))(form) }
        runCurrent()
        sheet.cancel()
        repository.gate?.complete(Unit)
        runCurrent()
        assertEquals(listOf(DataScope.Day), bus.emitted)
    }

    @Test
    fun `a failed save reloads nothing`() = runTest {
        repository.result = Outcome.Err(AppError.Network(interrupted = false))
        SaveTodayCheckIn(repository, bus, immediateAccountWrites())(form)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `an earlier day changed, deleted or found gone reloads the day, a failed write nothing`() = runTest {
        val update = UpdateCheckIn(repository, bus, immediateAccountWrites())
        val delete = DeleteCheckIn(repository, bus, immediateAccountWrites())
        update("c1", form)
        delete("c1")
        assertEquals(List(2) { DataScope.Day }, bus.emitted)
        repository.result = Outcome.Err(AppError.NotFound("No such check-in."))
        update("c1", form)
        delete("c1")
        assertEquals(List(4) { DataScope.Day }, bus.emitted)
        repository.result = Outcome.Err(AppError.Network(interrupted = false))
        update("c1", form)
        delete("c1")
        assertEquals(List(4) { DataScope.Day }, bus.emitted)
    }
}

private val saved =
    SavedCheckIn(
        id = "c1",
        date = LocalDate.of(2026, 12, 2),
        mood = 4,
        energy = 3,
        stress = null,
        sleepQuality = null,
        wins = "",
        challenges = "",
        notes = "",
        tags = emptyList(),
        relatedGoalId = null,
        relatedGoalTitle = null,
        source = "ios",
        createdAt = Instant.parse("2026-12-02T08:00:00Z"),
        updatedAt = Instant.parse("2026-12-02T08:00:00Z"),
    )

private class FakeCheckInRepository : CheckInRepository {
    var result: Outcome<SavedCheckIn> = Outcome.Ok(saved)
    val saves = mutableListOf<CheckInForm>()
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun checkIns(): Outcome<CheckIns> = error("not used")

    override suspend fun update(id: String, form: CheckInForm): Outcome<SavedCheckIn> = saveToday(form)

    override suspend fun delete(id: String): Outcome<Unit> =
        when (val answer = result) {
            is Outcome.Ok -> Outcome.Ok(Unit)
            is Outcome.Err -> answer
        }

    override suspend fun saveToday(form: CheckInForm): Outcome<SavedCheckIn> {
        saves += form
        gate?.await()
        return result
    }

    override suspend fun reply(): Outcome<CheckInReply?> = error("not used")

    override suspend fun goals(): Outcome<List<GoalOption>> = error("not used")
}
