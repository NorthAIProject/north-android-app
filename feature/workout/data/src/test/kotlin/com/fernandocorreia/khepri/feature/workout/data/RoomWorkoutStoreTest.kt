package com.fernandocorreia.khepri.feature.workout.data

import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.database.KhepriDatabase
import com.fernandocorreia.khepri.core.database.workout.WorkoutSnapshots
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.core.model.WorkoutExercise
import com.fernandocorreia.khepri.feature.workout.data.local.RoomOwedEnds
import com.fernandocorreia.khepri.feature.workout.data.local.RoomWorkoutStore
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.OwedEnd
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.Pause
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import com.fernandocorreia.khepri.feature.workout.domain.model.SetUpload
import com.fernandocorreia.khepri.feature.workout.domain.model.Workout
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutNotice
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutPhase
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import javax.inject.Provider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomWorkoutStoreTest {
    private val account = MutableStateFlow<String?>("a")
    private val signedIn =
        object : SignedInState {
            override val account = this@RoomWorkoutStoreTest.account
        }
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), KhepriDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val start = Instant.parse("2026-12-23T18:00:00.123456Z")
    private val upload = listOf(SetUpload.Saved("set-1"), SetUpload.Pending, SetUpload.Failed)

    /** Everything a workout can hold but suggestions, which are not kept. */
    private val workout =
        Workout(
            day =
                WorkoutDay(
                    "Monday",
                    "Full body",
                    listOf(
                        WorkoutExercise("Goblet squat", 3, "8", 90, "Chest up", "goblet-squat", hasArt = true),
                        WorkoutExercise("Prancha", 1, "", 0),
                    ),
                ),
            startedAt = start,
            phase = WorkoutPhase.Resting(start.plusMillis(90_500)),
            setNumber = 2,
            completedSets = 1,
            pause = Pause(start.plusSeconds(60), Duration.ofMillis(30_500)),
            pausedTotal = Duration.ofSeconds(12),
            recorded = RecordedSession("s1", "Strength", RecordedSession.Status.Paused, 12.5),
            notice = WorkoutNotice.Continuing("Strength"),
            logged = SetKind.entries.zip(upload) { kind, upload -> logged(kind, upload) },
            lastTime = mapOf("goblet-squat" to listOf(PastSet(1, 20.0, 8, SetKind.Work, 2))),
        )

    @After fun close() = database.close()

    private val rows = WorkoutSnapshots(database, Provider { signedIn })
    private val ends = RoomOwedEnds(rows)

    private fun store(at: Instant = start) =
        RoomWorkoutStore(
            rows,
            ends,
            ApiJson.default,
            Clock.fixed(at, ZoneOffset.UTC),
        )

    private fun logged(kind: SetKind, upload: SetUpload) =
        LoggedSet("id-$kind", "goblet-squat", "Goblet squat", "goblet-squat", 1, 22.5, 8, kind, 0, start, upload)

    @Test
    fun `it comes back as it was, every set with its server id`() = runTest {
        store().save(workout)
        assertEquals(workout, store().load())
        val plain = Workout(workout.day, start)
        store().save(plain)
        assertEquals(plain, store().load())
    }

    @Test
    fun `the server's refusal comes back in its words`() = runTest {
        val refusal = WorkoutNotice.NotRecorded(AppError.FieldValidation("Add your weight.", mapOf("weight" to "min")))
        store().save(workout.copy(notice = refusal))
        assertEquals(refusal, store().load()?.notice)
        store().save(workout.copy(notice = WorkoutNotice.NotRecorded(AppError.Network(interrupted = false))))
        assertNull(store().load()?.notice)
    }

    @Test
    fun `one left alone for half a day is thrown away`() = runTest {
        store().save(workout)
        assertEquals(workout, store(start + Duration.ofHours(11)).load())
        assertNull(store(start + Duration.ofHours(13)).load())
        val owed = ends.all().single()
        assertEquals("s1" to true, owed.sessionId to owed.discarded)
        assertEquals(workout.movingTime(start), owed.moving)
        assertNull(store().load())
    }

    @Test
    fun `one that cannot be read, or of another shape, is thrown away`() = runTest {
        store().save(workout)
        val row = requireNotNull(database.workouts().read("a"))
        val broken =
            listOf(
                row.copy(json = "{ not json"),
                row.copy(json = row.json.replace(start.toString(), "yesterday")),
                row.copy(version = row.version + 1),
            )
        broken.forEach {
            database.workouts().put(it)
            assertNull(store().load())
            assertNull(database.workouts().read("a"))
        }
    }

    @Test
    fun `another account signing in drops it, and nothing is written signed out`() = runTest {
        store().save(workout)
        account.value = null
        store().save(workout.copy(setNumber = 3))
        assertNull(store().load())
        account.value = "a"
        assertEquals(workout, store().load())
        account.value = "b"
        assertNull(store().load())
        account.value = "a"
        assertNull(store().load())
    }

    @Test
    fun `clearing leaves nothing`() = runTest {
        store().save(workout)
        store().clear()
        assertNull(database.workouts().read("a"))
    }

    @Test
    fun `a table that cannot be read or written stops nothing`() = runTest {
        database.useWriterConnection { it.executeSQL("DROP TABLE workout_snapshot") }
        store().save(workout)
        assertNull(store().load())
    }

    @Test
    fun `an end owed is kept for its account until it is told`() = runTest {
        val began = Instant.parse("2026-12-23T18:00:00.123Z")
        val end = OwedEnd("s1", began, began.plusSeconds(2_430), Duration.ofSeconds(2_400), discarded = false)
        ends.add(end.copy(sessionId = null, discarded = true, cancelled = true))
        ends.add(end)
        assertEquals(listOf(end), ends.all())
        ends.remove(end)
        assertEquals(emptyList<OwedEnd>(), ends.all())
        ends.add(end)
        account.value = "b"
        assertEquals(emptyList<OwedEnd>(), ends.all())
        account.value = "a"
        assertEquals(emptyList<OwedEnd>(), ends.all())
    }
}
