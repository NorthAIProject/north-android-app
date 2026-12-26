package com.fernandocorreia.khepri.feature.reviews.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapAudience
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekVolume
import com.fernandocorreia.khepri.feature.reviews.domain.repository.RecapRepository
import com.fernandocorreia.khepri.feature.reviews.domain.repository.ReportRepository
import com.fernandocorreia.khepri.feature.reviews.domain.repository.WeeklyReviewRepository
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.ArchiveReport
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.PostRecap
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.RateReport
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.SaveWeek
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** What each write tells the other screens, and that a refused one tells them nothing. */
class ReviewsUseCasesTest {
    private val refusal = Outcome.Err(AppError.Storage)
    private var refused = false
    private val bus = FakeDataChangeBus()
    private val writes = immediateAccountWrites()

    private fun <T> answer(value: T): Outcome<T> = if (refused) refusal else Outcome.Ok(value)

    private val recaps =
        object : RecapRepository {
            override suspend fun recap(range: RecapRange) = refusal

            override suspend fun post(range: RecapRange, shareTraining: Boolean) = answer(RecapAudience.Friends)
        }
    private val weeks =
        object : WeeklyReviewRepository {
            override suspend fun review() = refusal

            override suspend fun save(draft: WeekDraft) = answer(Unit)
        }
    private val reports =
        object : ReportRepository {
            override suspend fun reports(archived: Boolean) = refusal

            override suspend fun report(id: String) = refusal

            override suspend fun rate(id: String, helpful: Boolean?) = refusal

            override suspend fun archive(id: String) = answer(Unit)
        }

    private suspend fun writeAll() {
        PostRecap(recaps, bus, writes)(RecapRange.Week, shareTraining = true)
        SaveWeek(weeks, bus, writes)(WeekDraft(LocalDate.of(2026, 10, 5), emptyList(), emptyList(), WeekVolume.Hold))
        RateReport(reports, writes)("id", helpful = true)
        ArchiveReport(reports, bus, writes)("id")
    }

    @Test
    fun `each write names what it changed`() = runTest {
        writeAll()
        assertEquals(listOf(DataScope.Social, DataScope.Goals, DataScope.Training, DataScope.Reports), bus.emitted)
    }

    @Test
    fun `a refused write names nothing`() = runTest {
        refused = true
        writeAll()
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }
}
