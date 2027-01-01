package com.fernandocorreia.khepri.feature.training.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.endpoint.ExercisesApi
import com.fernandocorreia.khepri.core.api.endpoint.TrainingApi
import com.fernandocorreia.khepri.core.api.model.DayExerciseDto
import com.fernandocorreia.khepri.core.api.model.ExerciseListDto
import com.fernandocorreia.khepri.core.api.model.ExerciseSummaryDto
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.ReminderSchedule
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.database.KhepriDatabase
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.SnapshotCache
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.core.testing.FakeReminders
import com.fernandocorreia.khepri.feature.training.data.local.StoredTraining
import com.fernandocorreia.khepri.feature.training.data.repository.ExerciseFinderImpl
import com.fernandocorreia.khepri.feature.training.data.repository.HeldTraining
import com.fernandocorreia.khepri.feature.training.data.repository.IntakeRepositoryImpl
import com.fernandocorreia.khepri.feature.training.data.repository.PlanReminders
import com.fernandocorreia.khepri.feature.training.data.repository.PlannedWorkoutDays
import com.fernandocorreia.khepri.feature.training.data.repository.TrainingRemote
import com.fernandocorreia.khepri.feature.training.data.repository.TrainingRepositoryImpl
import com.fernandocorreia.khepri.feature.training.data.repository.TrainingShelf
import com.fernandocorreia.khepri.feature.training.data.repository.WeekRepositoryImpl
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.model.SessionChoice
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingNotice
import com.fernandocorreia.khepri.feature.training.domain.model.WeekRequest
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainingRepositoryImplTest {
    private val web = MockWebServer()
    private val server = TrainingServer()
    private val account = MutableStateFlow<String?>("a")
    private val signedIn =
        object : SignedInState {
            override val account = this@TrainingRepositoryImplTest.account
        }
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), KhepriDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()

    /** Wednesday 7 October 2026. */
    private val clock = Clock.fixed(Instant.parse("2026-10-07T09:00:00Z"), ZoneOffset.UTC)
    private val dispatchers =
        object : DispatcherProvider {
            override val main = Dispatchers.Default
            override val io = Dispatchers.Default
            override val default = Dispatchers.Default
        }
    private val cache = SnapshotCache(database, ApiJson.default, clock, dispatchers)
    private val accountScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val snapshots by lazy { AccountSnapshots(cache, Provider { signedIn }, accountScope, clock) }
    private val holder = HeldTraining(Provider { signedIn })
    private val reminders = FakeReminders()
    private lateinit var repository: TrainingRepositoryImpl
    private lateinit var weeks: WeekRepositoryImpl
    private lateinit var intake: IntakeRepositoryImpl
    private lateinit var finder: ExerciseFinderImpl

    @Before
    fun start() {
        web.dispatcher = server
        web.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val retrofit = khepriRetrofit(web.url("/").toString(), client)
        val api = retrofit.create(TrainingApi::class.java)
        val remote = TrainingRemote(api, clock)
        val plan = PlanReminders(remote, holder, reminders, FakeZone(null), clock, accountScope)
        val shelf = TrainingShelf(remote, snapshots, holder, plan, clock)
        repository = TrainingRepositoryImpl(api, remote, shelf, holder, AccountWrites(accountScope))
        weeks = WeekRepositoryImpl(api, remote, shelf, holder)
        intake = IntakeRepositoryImpl(api, remote, shelf, holder)
        finder = ExerciseFinderImpl(api, retrofit.create(ExercisesApi::class.java))
    }

    @After
    fun stop() {
        accountScope.cancel()
        web.close()
        database.close()
    }

    private suspend fun shown(): Training = requireNotNull(repository.observe().first { it != null }).value

    private suspend fun seed(stored: StoredTraining) =
        cache.putIf({ true }, "a", "training", stored, StoredTraining.serializer())

    private suspend fun awaitCall(call: String) =
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (server.sent(call).isEmpty()) delay(5) } }

    private fun startTimeAnswers(id: String, start: String?, code: Int = 200) =
        server.answer(START_TIME, TrainingServer.planAnswer(planDto(id, start), code))

    @Test
    fun `an edit shows the version it made`() = runTest {
        assertEquals(Outcome.Ok(Unit), repository.refresh())
        assertEquals("v1", shown().plan?.id)
        startTimeAnswers("v2", "07:00")
        assertEquals(Outcome.Ok(true), repository.edit("v1", SEVEN))
        val training = shown()
        assertEquals("v2", training.plan?.id)
        assertEquals(LocalTime.of(7, 0), training.plan?.days?.first()?.startTime)
        assertNull(training.notice)
        assertFalse(training.isEditing)
        assertEquals("""{"startTime":"07:00"}""", server.sent(START_TIME).single().body)
        assertEquals("the week is read again", 2, server.sent("GET training/week").size)
    }

    @Test
    fun `an edit on a replaced version shows the newest and says so`() = runTest {
        repository.refresh()
        startTimeAnswers("newest", null, code = 409)
        assertEquals(Outcome.Ok(true), repository.edit("v1", SEVEN))
        assertEquals("newest", shown().plan?.id)
        assertEquals(TrainingNotice.ChangedElsewhere, shown().notice)
    }

    @Test
    fun `a day opened before an edit shows the edit, through every version since`() = runTest {
        repository.refresh()
        startTimeAnswers("v2", "07:00")
        repository.edit("v1", SEVEN)
        assertEquals("v2", shown().detail("v1")?.id)
        assertEquals(Outcome.Ok(Unit), repository.loadPlan("v1"))
        assertEquals("the replaced version is not read again", 1, server.sent("GET training/plans/v1").size)
        server.answer("PUT training/plans/v2/days/0/start-time", TrainingServer.planAnswer(planDto("newest"), 409))
        repository.edit("v2", SEVEN)
        assertEquals("newest", shown().detail("v1")?.id)
        assertTrue(shown().isFollowed("v1"))
    }

    @Test
    fun `an edit that made no new version replaces nothing`() = runTest {
        repository.refresh()
        startTimeAnswers("v1", "07:00")
        repository.edit("v1", SEVEN)
        assertEquals(LocalTime.of(7, 0), shown().detail("v1")?.days?.first()?.startTime)
        assertTrue(shown().replacedBy.isEmpty())
    }

    @Test
    fun `an edit that failed keeps the plan and says why`() = runTest {
        repository.refresh()
        server.answer(START_TIME, TrainingServer.error(500, "down"))
        assertTrue(repository.edit("v1", SEVEN) is Outcome.Err)
        assertEquals("v1", shown().plan?.id)
        assertTrue((shown().notice as TrainingNotice.Failed).error is AppError.Server)
        assertFalse(shown().isEditing)
        startTimeAnswers("v2", "07:00")
        repository.edit("v1", SEVEN)
        assertNull("the next one that works clears it", shown().notice)
    }

    @Test
    fun `a second edit while one runs is not sent`() = runTest {
        repository.refresh()
        startTimeAnswers("v2", "07:00")
        val gate = server.hold(START_TIME)
        val first = async { repository.edit("v1", SEVEN) }
        awaitCall(START_TIME)
        assertTrue(shown().isEditing)
        assertEquals(Outcome.Ok(false), repository.edit("v1", PlanEdit.Remove(0, 0)))
        gate.countDown()
        assertEquals(Outcome.Ok(true), first.await())
        assertEquals("v2", shown().plan?.id)
    }

    @Test
    fun `a load that began before an edit does not bring the old version back`() = runTest {
        repository.refresh()
        startTimeAnswers("v2", "07:00")
        val gate = server.hold("GET training/plans/v1")
        val load = async { repository.refresh() }
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { while (server.sent("GET training/plans/v1").size < 2) delay(5) }
        }
        repository.edit("v1", SEVEN)
        gate.countDown()
        assertEquals(Outcome.Ok(Unit), load.await())
        assertEquals("v2", shown().plan?.id)
    }

    @Test
    fun `no plans means empty`() = runTest {
        server.plans()
        repository.refresh()
        assertEquals(Training(plan = null), shown())
        assertTrue(server.sent("GET training/week").isEmpty())
    }

    @Test
    fun `loading reads the week, and the other plan it takes a session from`() = runTest {
        server.plans("v1", "other")
        server.plan(planDto("other"))
        server.week(weekDto(sessionDto("v1"), sessionDto("other", "Friday", "2026-10-09"), custom = true))
        repository.refresh()
        val training = shown()
        assertEquals(true, training.week?.custom)
        assertEquals(listOf("other"), training.otherPlans.map { it.id })
        assertEquals("Plan other", training.detail("other")?.name)
        assertFalse(training.isFollowed("other"))
    }

    @Test
    fun `a week that fails leaves the plan, and the week that was shown`() = runTest {
        server.answer("GET training/week", TrainingServer.error(500, "down"))
        assertEquals(Outcome.Ok(Unit), repository.refresh())
        assertEquals("v1", shown().plan?.id)
        assertNull(shown().week)
        server.week(weekDto(sessionDto("v1")))
        repository.refresh()
        server.answer("GET training/week", TrainingServer.error(500, "down"))
        repository.refresh()
        assertEquals(1, shown().week?.sessions?.size)
    }

    @Test
    fun `what is stored is painted before the server answers, and a failure keeps it`() = runTest {
        seed(StoredTraining(planDto("stored")))
        assertEquals("stored", shown().plan?.id)
        server.answer("GET training/plans", TrainingServer.error(500, "down"))
        assertTrue(repository.refresh() is Outcome.Err)
        val cached = repository.observe().first { it?.refreshError != null }
        assertEquals("stored", cached?.value?.plan?.id)
        server.plans("v1")
        repository.refresh()
        assertEquals("v1", shown().plan?.id)
        assertNull(repository.observe().first { it?.refreshError == null }?.refreshError)
    }

    @Test
    fun `a week that fails after a relaunch leaves the stored one, on disk too`() = runTest {
        seed(StoredTraining(planDto("v1"), week = weekDto(sessionDto("v1"))))
        server.answer("GET training/week", TrainingServer.error(500, "down"))
        assertEquals(Outcome.Ok(Unit), repository.refresh())
        assertEquals(1, shown().week?.sessions?.size)
        assertEquals(1, snapshots.observe(StoredTraining.SNAPSHOT).first()?.value?.week?.days?.size)
    }

    @Test
    fun `a stored week that is over is not this week`() = runTest {
        val week = weekDto(sessionDto("v1"))
        seed(StoredTraining(planDto("v1"), week = week.copy(weekStart = week.weekStart.minusWeeks(1))))
        assertEquals("v1", shown().plan?.id)
        assertNull(shown().week)
    }

    @Test
    fun `an edit is in the stored week too, before the week was read again`() = runTest {
        server.week(weekDto(sessionDto("v1")))
        repository.refresh()
        server.answer("GET training/week", TrainingServer.error(500, "down"))
        startTimeAnswers("v2", "07:00")
        repository.edit("v1", SEVEN)
        assertEquals("v2", snapshots.observe(StoredTraining.SNAPSHOT).first()?.value?.week?.days?.single()?.planId)
    }

    @Test
    fun `an edit that answers after another plan was followed does not bring the old one back`() = runTest {
        repository.refresh()
        val gate = server.hold("PUT training/plans/v1/days/0/start-time")
        startTimeAnswers("v2", "07:00")
        val edit = async(Dispatchers.Default) { repository.edit("v1", SEVEN) }
        awaitCall("PUT training/plans/v1/days/0/start-time")
        server.plans("other")
        server.plan(planDto("other"))
        server.answer("POST training/plans/other/activate", TrainingServer.planAnswer(planDto("other")))
        repository.follow("other")
        gate.countDown()
        edit.await()
        assertEquals("other", shown().plan?.id)
    }

    @Test
    fun `a failure goes once training was read again`() = runTest {
        repository.refresh()
        startTimeAnswers("v2", "07:00", code = 500)
        repository.edit("v1", SEVEN)
        assertTrue(shown().notice is TrainingNotice.Failed)
        repository.refresh()
        assertNull(shown().notice)
    }

    @Test
    fun `an edit of a stored plan asks the server what is newest first`() = runTest {
        seed(StoredTraining(planDto("stored")))
        assertEquals(Outcome.Ok(false), repository.edit("stored", SEVEN))
        assertEquals("v1", shown().plan?.id)
        assertEquals(TrainingNotice.ChangedElsewhere, shown().notice)
        assertTrue(server.calls.none { it.method == "PUT" })
    }

    @Test
    fun `following another plan shows it and reads everything again`() = runTest {
        server.plans("v1", "other")
        repository.refresh()
        server.answer("POST training/plans/other/activate", TrainingServer.planAnswer(planDto("other")))
        server.plans("other", "v1")
        server.plan(planDto("other"))
        assertEquals(Outcome.Ok(Unit), repository.follow("other"))
        assertEquals("other", shown().plan?.id)
        assertEquals(listOf("v1"), shown().otherPlans.map { it.id })
        assertTrue(repository.follow("gone") is Outcome.Err)
        assertTrue(shown().notice is TrainingNotice.Failed)
    }

    @Test
    fun `a new plan is shown even when what follows it cannot be read`() = runTest {
        repository.refresh()
        server.answer("POST training/plans", TrainingServer.planAnswer(planDto("new"), 201))
        server.answer("GET training/plans", TrainingServer.error(500, "down"))
        val answers = TrainingIntake("  Get strong ", "beginner", 2, 45, setOf("bench"), " ", setOf("Friday", "Monday"))
        assertEquals(Outcome.Ok(Unit), intake.create(answers))
        assertEquals("new", shown().plan?.id)
        assertEquals(
            """{"goal":"Get strong","experience":"beginner","daysPerWeek":2,"sessionMinutes":45,""" +
                """"equipment":["bench"],"weekdays":["Monday","Friday"]}""",
            server.sent("POST training/plans").single().body,
        )
    }

    @Test
    fun `no intake yet is an answer, not a failure`() = runTest {
        assertEquals(Outcome.Ok(null), intake.latest())
        server.answer("GET training/intake", TrainingServer.error(500, "down"))
        assertTrue(intake.latest() is Outcome.Err)
    }

    @Test
    fun `each edit is sent to its own place`() = runTest {
        val edits =
            mapOf(
                PlanEdit.StartTime(0, null) to (START_TIME to """{"startTime":""}"""),
                PlanEdit.Add(0, "row") to ("POST training/plans/v1/days/0/exercises" to """{"catalogSlug":"row"}"""),
                PlanEdit.Swap(0, 1, "row") to
                    ("PUT training/plans/v1/days/0/exercises/1" to """{"catalogSlug":"row"}"""),
                PlanEdit.Remove(0, 1) to ("DELETE training/plans/v1/days/0/exercises/1" to ""),
                PlanEdit.Move(0, 1, up = true) to
                    ("POST training/plans/v1/days/0/exercises/1/move" to """{"direction":"up"}"""),
                PlanEdit.Prescribe(0, 1, 4, "8-12", 90) to
                    ("PUT training/plans/v1/days/0/exercises/1/prescription" to
                        """{"sets":4,"reps":"8-12","restSeconds":90}"""),
            )
        repository.refresh()
        edits.forEach { (edit, sent) ->
            server.answer(sent.first, TrainingServer.planAnswer(planDto("v1")))
            assertEquals(Outcome.Ok(true), repository.edit("v1", edit))
            assertEquals(sent.second, server.sent(sent.first).single().body)
        }
    }

    @Test
    fun `a saved week is shown, with its pinned sessions sent in week order`() = runTest {
        server.plan(planDto("other"))
        repository.refresh()
        server.answer("PUT training/week", TrainingServer.weekAnswer(weekDto(sessionDto("other"), custom = true)))
        val request =
            WeekRequest.forWeekdays("v1", setOf("Tuesday", "Monday"), mapOf("Tuesday" to SessionChoice("other", 0)))
        assertEquals(Outcome.Ok(Unit), weeks.save(request, next = false))
        assertEquals(true, shown().week?.custom)
        assertEquals("other", shown().detail("other")?.id)
        assertEquals(
            """{"weekdays":["Monday","Tuesday"],"planId":"v1",""" +
                """"assignments":[{"weekday":"Tuesday","planId":"other","dayIndex":0}]}""",
            server.sent("PUT training/week").single().body,
        )
        server.answer("DELETE training/week?week=next", TrainingServer.weekAnswer(weekDto()))
        assertEquals(Outcome.Ok(Unit), weeks.reset(next = true))
        assertEquals("next week is not this one", true, shown().week?.custom)
    }

    @Test
    fun `a week saved before the plan was read is shown with it`() = runTest {
        seed(StoredTraining(planDto("stored")))
        val week = weekDto(sessionDto("v1"), custom = true)
        server.answer("PUT training/week", TrainingServer.weekAnswer(week))
        server.week(week)
        assertEquals(Outcome.Ok(Unit), weeks.save(WeekRequest.forCount("v1", 1), next = false))
        assertEquals("v1", shown().plan?.id)
        assertEquals(true, shown().week?.custom)
    }

    @Test
    fun `signing out clears what is held, and an answer that comes after is dropped`() = runTest {
        repository.refresh()
        server.answer("POST training/plans", TrainingServer.planAnswer(planDto("new"), 201))
        val gate = server.hold("POST training/plans")
        val late = async { intake.create(TrainingIntake("g", "beginner", 3, 45)) }
        awaitCall("POST training/plans")
        account.value = null
        holder.afterLogout(SignOutReason.Explicit)
        snapshots.afterLogout(SignOutReason.Explicit)
        gate.countDown()
        late.await()
        assertNull(holder.held.value.stored)
        assertNull(repository.observe().first())
        assertEquals(Outcome.Err(AppError.SignedOut), repository.refresh())
    }

    @Test
    fun `the library is searched by word and muscle`() = runTest {
        val row = ExerciseSummaryDto("row", "Row", "strength", "barbell", "beginner", listOf("lats"), hasArt = true)
        server.answer(
            "GET exercises?q=ro&muscle=lats&limit=60",
            TrainingServer.listAnswer(ExerciseListDto(listOf(row), 1)),
        )
        assertEquals(
            Outcome.Ok(listOf(ExerciseListing("row", "Row", listOf("lats"), "barbell", hasArt = true))),
            finder.search(" ro ", "lats"),
        )
    }

    @Test
    fun `a workout has this week's sets, once where the plan states none`() = runTest {
        val days = PlannedWorkoutDays(repository)
        val exercises =
            listOf(exercise("Squat", 4, thisWeek = 2), exercise("Curl", 2, thisWeek = 0), exercise("Prancha", 0))
        val day = planDto("v1").days.single().copy(exercises = exercises)
        server.plan(planDto("v1").copy(days = listOf(day)))
        val answer = (days.day("v1", 0, "Tuesday") as Outcome.Ok).value
        assertEquals("Tuesday", answer.weekday)
        assertEquals(listOf("Squat" to 2, "Prancha" to 1), answer.exercises.map { it.name to it.sets })
    }

    @Test
    fun `a workout starts from the kept plan with no connection, and from another plan only once read`() = runTest {
        val days = PlannedWorkoutDays(repository)
        seed(StoredTraining(planDto("v1"), others = listOf(summaryDto("p2"))))
        web.close()
        assertTrue(days.day("v1", 0, "Monday") is Outcome.Ok)
        assertTrue(days.day("p2", 0, "Monday") is Outcome.Err)
        assertEquals(Outcome.Err(AppError.NotFound(null)), days.day("v1", 5, "Monday"))
    }

    private fun times(schedule: ReminderSchedule) = schedule.sessions.map { "${it.time}" }

    @Test
    fun `a load, an edit and a saved week each change what is reminded of`() = runTest {
        server.plan(planDto("v1", "06:00"))
        server.week(weekDto(sessionDto("v1", date = "2026-10-08").copy(startTime = "06:00")))
        repository.refresh()
        reminders.await { times(it) == listOf("06:00") }

        startTimeAnswers("v2", "07:00")
        server.plan(planDto("v2", "07:00"))
        server.week(weekDto(sessionDto("v2", date = "2026-10-08").copy(startTime = "07:00")))
        repository.edit("v1", SEVEN)
        reminders.await { times(it) == listOf("07:00") }

        val next = TrainingServer.weekAnswer(weekDto(sessionDto("v2", date = "2026-10-13").copy(startTime = "09:30")))
        server.answer("PUT training/week?week=next", next)
        server.answer("GET training/week?week=next", next)
        weeks.save(WeekRequest.forCount("v2", 1), next = true)
        reminders.await { times(it) == listOf("07:00", "09:30") }
        assertEquals("a", reminders.followed.value?.first)
    }

    @Test
    fun `what is painted from disk, with no connection, changes nothing that is reminded of`() = runTest {
        seed(StoredTraining(planDto("v1", "06:00")))
        web.close()
        assertTrue(repository.refresh() is Outcome.Err)
        assertEquals("v1", shown().plan?.id)
        assertNull(reminders.followed.value)
    }

    private fun exercise(name: String, sets: Int, thisWeek: Int? = null) =
        DayExerciseDto(name, sets, "8", 60, "", false, emptyList(), emptyList(), thisWeekSets = thisWeek)

    private companion object {
        const val START_TIME = "PUT training/plans/v1/days/0/start-time"
        val SEVEN = PlanEdit.StartTime(0, LocalTime.of(7, 0))
    }
}
