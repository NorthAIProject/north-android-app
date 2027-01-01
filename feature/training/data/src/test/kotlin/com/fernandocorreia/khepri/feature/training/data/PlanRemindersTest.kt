package com.fernandocorreia.khepri.feature.training.data

import com.fernandocorreia.khepri.core.api.endpoint.TrainingApi
import com.fernandocorreia.khepri.core.api.model.DayExerciseDto
import com.fernandocorreia.khepri.core.api.model.PlanDetailDto
import com.fernandocorreia.khepri.core.api.model.TrainingDayDto
import com.fernandocorreia.khepri.core.api.model.TrainingWeekDto
import com.fernandocorreia.khepri.core.common.ReminderSchedule
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.TimedSession
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.core.testing.FakeReminders
import com.fernandocorreia.khepri.feature.training.data.local.StoredTraining
import com.fernandocorreia.khepri.feature.training.data.repository.HeldTraining
import com.fernandocorreia.khepri.feature.training.data.repository.PlanReminders
import com.fernandocorreia.khepri.feature.training.data.repository.TrainingRemote
import com.fernandocorreia.khepri.feature.training.data.repository.weekdayNamed
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** What the phone is given to remind of (iOS `TrainingWeekStoreTests` and the plan half of `WorkoutReminderTests`). */
class PlanRemindersTest {
    private val web = MockWebServer()
    private val server = TrainingServer()
    private val lisbon = ZoneId.of("Europe/Lisbon")
    private val zone = FakeZone(lisbon)
    private val reminders = FakeReminders()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val clock = Clock.fixed(Instant.parse("2026-10-07T09:00:00Z"), ZoneOffset.UTC)
    private val signedIn =
        object : SignedInState {
            override val account = MutableStateFlow<String?>("a")
        }
    private val holder = HeldTraining({ signedIn })
    private lateinit var plan: PlanReminders

    @BeforeEach
    fun start() {
        web.dispatcher = server
        web.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val remote =
            TrainingRemote(khepriRetrofit(web.url("/").toString(), client).create(TrainingApi::class.java), clock)
        plan = PlanReminders(remote, holder, reminders, zone, clock, scope)
    }

    @AfterEach
    fun stop() {
        scope.cancel()
        web.close()
    }

    private fun hold(plan: PlanDetailDto?, week: TrainingWeekDto? = null) {
        holder.change("a") { it.copy(stored = StoredTraining(plan, week = week)) }
    }

    private suspend fun schedule(what: (ReminderSchedule) -> Boolean = { true }): ReminderSchedule {
        plan.follow("a")
        return reminders.await(what)
    }

    private fun nextWeek(week: TrainingWeekDto) = server.answer(NEXT, TrainingServer.weekAnswer(week))

    private fun session(date: String, start: String?) =
        sessionDto("v1", date = date).copy(focus = "Lower A", startTime = start)

    private fun dated(date: String, time: String) =
        TimedSession.Dated("Lower A", LocalTime.parse(time), LocalDate.parse(date))

    @Test
    fun `both weeks' timed sessions on their dates, without those that are done`() = runTest {
        nextWeek(weekDto(session("2026-10-13", "07:00"), session("2026-10-15", null)))
        hold(
            planDto("v1", "06:00"),
            weekDto(session("2026-10-06", "18:00").copy(completed = true), session("2026-10-08", "18:00")),
        )
        assertEquals(
            ReminderSchedule(listOf(dated("2026-10-08", "18:00"), dated("2026-10-13", "07:00")), lisbon),
            schedule(),
        )
    }

    @Test
    fun `a next week that cannot be read is left out`() = runTest {
        hold(planDto("v1", "06:00"), weekDto(session("2026-10-08", "18:00")))
        assertEquals(listOf(dated("2026-10-08", "18:00")), schedule().sessions)
    }

    @Test
    fun `with no week the plan's own days, by their place in the plan`() = runTest {
        val squat = DayExerciseDto("Goblet squat", 3, "8", 90, "dumbbell", true, emptyList(), emptyList())
        fun day(weekday: String, start: String?) =
            TrainingDayDto(weekday, "Full body", listOf(squat), completedThisWeek = false, false, start)
        hold(planDto("v1").copy(days = listOf(day("Monday", "07:30"), day("Wednesday", null), day("Friday", "18:00"))))
        assertEquals(
            listOf(
                TimedSession.Weekly("Full body", LocalTime.of(7, 30), DayOfWeek.MONDAY, "v1", 0, "Goblet squat"),
                TimedSession.Weekly("Full body", LocalTime.of(18, 0), DayOfWeek.FRIDAY, "v1", 2, "Goblet squat"),
            ),
            schedule().sessions,
        )
    }

    @Test
    fun `no plan is nothing to remind of`() = runTest {
        nextWeek(weekDto(session("2026-10-13", "07:00")))
        hold(plan = null)
        assertEquals(emptyList<TimedSession>(), schedule().sessions)
    }

    @Test
    fun `the phone's zone until the account's is known`() = runTest {
        zone.zone = null
        hold(planDto("v1", "06:00"))
        assertEquals(ZoneOffset.UTC, schedule().zone)
    }

    @Test
    fun `a newer call takes an older one's place`() = runTest {
        hold(planDto("v1"))
        nextWeek(weekDto(session("2026-10-13", "07:00")))
        val gate = server.hold(NEXT)
        plan.follow("a")
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (server.sent(NEXT).isEmpty()) delay(5) } }
        nextWeek(weekDto(session("2026-10-14", "08:00")))
        server.hold(NEXT).countDown()
        assertEquals(listOf(dated("2026-10-14", "08:00")), schedule().sessions)
        gate.countDown()
        scope.coroutineContext.job.children.forEach { it.join() }
        assertEquals(listOf(dated("2026-10-14", "08:00")), reminders.await().sessions)
    }

    @Test
    fun `weekday names are read loosely`() {
        assertEquals(List(3) { DayOfWeek.MONDAY }, listOf("Monday", " monday ", "MONDAY").map(::weekdayNamed))
        assertNull(weekdayNamed("Lunes"))
    }

    private companion object {
        const val NEXT = "GET training/week?week=next"
    }
}
