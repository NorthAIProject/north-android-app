package com.fernandocorreia.khepri.feature.training.ui.markdone

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityLog
import com.fernandocorreia.khepri.feature.training.domain.repository.ActivityRepository
import com.fernandocorreia.khepri.feature.training.domain.usecase.MarkDone
import com.fernandocorreia.khepri.feature.training.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.training.ui.FakeTrainingRepository
import com.fernandocorreia.khepri.feature.training.ui.thisWeek
import com.fernandocorreia.khepri.feature.training.ui.training
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class MarkDoneViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    private val repository = FakeTrainingRepository()
    private val navigator = FakeNavigator()
    private val logged = mutableListOf<ActivityLog>()
    private var answer: Outcome<Unit> = Outcome.Ok(Unit)
    private val route = Sheet.MarkDone("2026-12-21")
    private val model by lazy {
        val activities =
            object : ActivityRepository {
                override suspend fun log(activity: ActivityLog): Outcome<Unit> {
                    logged += activity
                    return answer
                }
            }
        val clock = Clock.fixed(Instant.parse("2026-12-23T18:00:00Z"), ZoneOffset.UTC)
        val markDone = MarkDone(activities, repository, immediateAccountWrites(), clock, FakeDataChangeBus())
        MarkDoneViewModel(route, markDone, navigator, SavedStateHandle())
    }

    private fun week(completed: Boolean) {
        val week = thisWeek.copy(sessions = thisWeek.sessions.map { it.copy(completed = completed) })
        repository.training.value = Cached(training.copy(week = week), Instant.EPOCH)
    }

    @Test
    fun `a refused save keeps the sheet and its minutes, and the next one closes it with training read again`() {
        week(completed = false)
        answer = Outcome.Err(AppError.Network(interrupted = false))
        model.onEvent(MarkDoneEvent.Minutes(45))
        model.onEvent(MarkDoneEvent.Save)
        assertEquals(MarkDoneUiState(45, saving = false, AppError.Network(interrupted = false)), model.state.value)
        assertTrue(navigator.closed.isEmpty())
        answer = Outcome.Ok(Unit)
        model.onEvent(MarkDoneEvent.Save)
        val evening = Instant.parse("2026-12-21T18:00:00Z")
        assertEquals(ActivityLog(ActivityLog.STRENGTH, evening, 45), logged.last())
        assertEquals(1, repository.refreshes)
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `a day finished in the meantime is not logged twice`() {
        week(completed = true)
        model.onEvent(MarkDoneEvent.Save)
        assertTrue(logged.isEmpty())
        assertEquals(AppError.InvalidResponse, model.state.value.error)
    }
}
