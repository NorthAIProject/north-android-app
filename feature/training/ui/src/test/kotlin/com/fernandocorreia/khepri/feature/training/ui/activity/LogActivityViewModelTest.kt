package com.fernandocorreia.khepri.feature.training.ui.activity

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.review.ReviewPrompter
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.FakeReviewStore
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityHistory
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityKind
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityLog
import com.fernandocorreia.khepri.feature.training.domain.usecase.LogActivity
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveActivity
import com.fernandocorreia.khepri.feature.training.domain.usecase.RefreshActivity
import com.fernandocorreia.khepri.feature.training.ui.FakeActivityRepository
import com.fernandocorreia.khepri.feature.training.ui.FakeNavigator
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class LogActivityViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    /** 18:30 in Lisbon, an hour ahead of UTC in October. */
    private val clock = Clock.fixed(Instant.parse("2026-10-14T17:30:00Z"), ZoneId.of("Europe/Lisbon"))
    private val activities = FakeActivityRepository()
    private val reviews = FakeReviewStore()
    private val bus = FakeDataChangeBus()
    private val navigator = FakeNavigator()
    private val saved = SavedStateHandle()
    private val history = ActivityHistory(emptyList(), listOf(ActivityKind("running", "Running", "cardio")))

    private fun open(): LogActivityViewModel {
        val prompter = ReviewPrompter(reviews, clock, CoroutineScope(Dispatchers.Unconfined))
        return LogActivityViewModel(
            ObserveActivity(activities),
            RefreshActivity(activities),
            LogActivity(activities, immediateAccountWrites(), prompter, bus),
            navigator,
            clock,
            saved,
        )
    }

    @Test
    fun `an activity is sent as it was filled in, counts as a success and closes the sheet`() {
        activities.history.held.value = Cached(history, Instant.EPOCH)
        val model = open()
        assertEquals(LocalDateTime.of(2026, 10, 14, 17, 30), model.state.value.startedAt)
        assertFalse(model.state.value.canSave)
        listOf(
                LogActivityEvent.Kind("running"),
                LogActivityEvent.Date(LocalDate.of(2026, 10, 13)),
                LogActivityEvent.Time(LocalTime.of(7, 15)),
                LogActivityEvent.Minutes(35),
                LogActivityEvent.Distance("5,2"),
                LogActivityEvent.Save,
            )
            .forEach(model::onEvent)
        assertEquals(
            listOf(ActivityLog("running", Instant.parse("2026-10-13T06:15:00Z"), 35, 5.2)),
            activities.logged,
        )
        assertEquals(1, reviews.stored.value.successCount)
        assertEquals(listOf(DataScope.Training), bus.emitted)
        assertEquals(listOf<Route>(Sheet.LogActivity), navigator.closed)
        assertEquals(0, activities.history.refreshes)
    }

    @Test
    fun `a start still to come becomes now`() {
        val model = open()
        model.onEvent(LogActivityEvent.Time(LocalTime.of(23, 0)))
        assertEquals(LocalDateTime.of(2026, 10, 14, 18, 30), model.state.value.startedAt)
    }

    @Test
    fun `a distance is a number above zero, or nothing`() {
        val model = open()
        model.onEvent(LogActivityEvent.Kind("running"))
        listOf("0", "-3", "1e5", "NaN", "5,2.1", "3d", ",").forEach {
            model.onEvent(LogActivityEvent.Distance(it))
            assertFalse(model.state.value.canSave, it)
        }
        listOf("", " ", "5", "5.2", ",5", " 12, ").forEach {
            model.onEvent(LogActivityEvent.Distance(it))
            assertTrue(model.state.value.canSave, it)
        }
    }

    @Test
    fun `kinds that could not be read are read again, or come with the history`() {
        val model = open()
        assertTrue(model.state.value.canRetry)
        activities.history.answer = Outcome.Ok(history)
        model.onEvent(LogActivityEvent.Retry)
        assertEquals(history.kinds, model.state.value.kinds)
        assertNull(model.state.value.error)
        activities.history.held.value = null
        activities.history.answer = Outcome.Err(AppError.Network(interrupted = false))
        val other = open()
        assertTrue(other.state.value.canRetry)
        activities.history.held.value = Cached(history, Instant.EPOCH)
        assertEquals(history.kinds, other.state.value.kinds)
        assertFalse(other.state.value.canRetry)
    }

    @Test
    fun `a failure keeps the form, which also survives process death`() {
        activities.history.answer = Outcome.Ok(history)
        activities.written = Outcome.Err(AppError.Network(interrupted = false))
        val model = open()
        model.onEvent(LogActivityEvent.Kind("running"))
        model.onEvent(LogActivityEvent.Date(LocalDate.of(2026, 10, 12)))
        model.onEvent(LogActivityEvent.Distance("10"))
        model.onEvent(LogActivityEvent.Save)
        assertEquals(AppError.Network(interrupted = false), model.state.value.error)
        assertTrue(navigator.closed.isEmpty())
        assertTrue(bus.emitted.isEmpty())
        val restored = open().state.value
        assertEquals(model.state.value.copy(error = null), restored)
        assertEquals(history.kinds, restored.kinds)
        assertNull(restored.error)
    }
}
