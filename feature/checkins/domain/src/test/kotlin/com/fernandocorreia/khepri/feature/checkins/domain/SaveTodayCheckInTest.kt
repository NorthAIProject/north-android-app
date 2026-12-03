package com.fernandocorreia.khepri.feature.checkins.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInReply
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.model.TodayCheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.repository.CheckInRepository
import com.fernandocorreia.khepri.feature.checkins.domain.usecase.SaveTodayCheckIn
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SaveTodayCheckInTest {
    private val bus = FakeDataChangeBus()
    private val repository = FakeCheckInRepository()
    private val form = CheckInForm(4, 3, null, null, emptyList(), null, "", "", "")

    @Test
    fun `a saved check-in reloads the day once`() = runTest {
        assertEquals(Outcome.Ok(saved), SaveTodayCheckIn(repository, bus)(form))
        assertEquals(listOf(form), repository.saves)
        assertEquals(listOf(DataScope.Day), bus.emitted)
    }

    @Test
    fun `a failed save reloads nothing`() = runTest {
        repository.result = Outcome.Err(AppError.Network(interrupted = false))
        SaveTodayCheckIn(repository, bus)(form)
        assertEquals(emptyList<DataScope>(), bus.emitted)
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

    override suspend fun today(): Outcome<TodayCheckIns> = error("not used")

    override suspend fun saveToday(form: CheckInForm): Outcome<SavedCheckIn> {
        saves += form
        return result
    }

    override suspend fun reply(): Outcome<CheckInReply?> = error("not used")

    override suspend fun goals(): Outcome<List<GoalOption>> = error("not used")
}
