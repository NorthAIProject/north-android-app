package com.fernandocorreia.khepri.feature.wellbeing.data

import com.fernandocorreia.khepri.core.api.endpoint.CareApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.wellbeing.data.repository.CareRepositoryImpl
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.CareChange
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DayAmount
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Drink
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Habit
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.HabitArea
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Night
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Reminder
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Water
import java.time.Instant
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CareRepositoryImplTest {
    private val server = StubServer()
    private val repository = CareRepositoryImpl(server.retrofit.create(CareApi::class.java))

    @AfterEach fun stop() = server.close()

    private val night = Night(minutes = 452, quality = 4, bedtime = "23:10", wakeTime = "06:45")

    /** Makes [change], answered as the contract says, and returns the request it made. */
    private fun sent(change: CareChange, code: Int = 200): String = runBlocking {
        server.answer(server.golden("care"), code)
        assertTrue(repository.change(change) is Outcome.Ok)
        server.sent()
    }

    @Test
    fun `the page is read whole`() = runBlocking {
        server.answer(server.golden("care"))
        val care =
            Care(
                Water(
                    totalMl = 1250,
                    targetMl = 2500,
                    listOf(Drink("e1e1e1e1-e1e1-e1e1-e1e1-e1e1e1e1e1e1", 500, Instant.parse("2026-09-24T09:00:00Z"))),
                ),
                night,
                listOf(
                    Habit(
                        "f2f2f2f2-f2f2-f2f2-f2f2-f2f2f2f2f2f2",
                        "Stretch 10 minutes",
                        streak = 4,
                        doneToday = true,
                        scheduledToday = true,
                    )
                ),
                listOf(
                    Reminder(
                        "a3a3a3a3-a3a3-a3a3-a3a3-a3a3a3a3a3a3",
                        "Protein after training",
                        "19:30",
                        enabled = true,
                        due = true,
                    )
                ),
                listOf(DayAmount("Mon", 2100.0), DayAmount("Tue", 1250.0)),
                listOf(DayAmount("Mon", 7.1), DayAmount("Tue", 7.5)),
            )
        assertEquals(Outcome.Ok(care), repository.care())
        assertEquals("GET care", server.sent())
    }

    @Test
    fun `each change sends what the contract asks`() {
        assertEquals("""POST care/water {"amountMl":330}""", sent(CareChange.AddDrink(330), code = 201))
        assertEquals("DELETE care/water/e1", sent(CareChange.UndoDrink("e1")))
        assertEquals(
            """POST care/habits {"name":"Stretch","domain":"personal","daysOfWeek":[0,1,5]}""",
            sent(CareChange.AddHabit("Stretch", HabitArea.Personal, setOf(5, 0, 1)), code = 201),
        )
        assertEquals("""PUT care/habits/h1/done {"value":true}""", sent(CareChange.MarkHabit("h1", done = true)))
        assertEquals("DELETE care/habits/h1", sent(CareChange.DeleteHabit("h1")))
        assertEquals(
            """POST care/reminders {"label":"Protein","timeOfDay":"07:05","daysOfWeek":[1,3]}""",
            sent(CareChange.AddReminder("Protein", LocalTime.of(7, 5), setOf(3, 1)), code = 201),
        )
        assertEquals(
            """PUT care/reminders/r1/enabled {"value":false}""",
            sent(CareChange.SwitchReminder("r1", on = false)),
        )
        assertEquals("DELETE care/reminders/r1", sent(CareChange.DeleteReminder("r1")))
    }

    @Test
    fun `a night goes back with everything it has, and without what it has not`() {
        assertEquals(
            """PUT care/sleep {"durationMinutes":452,"quality":4,"bedtime":"23:10","wakeTime":"06:45","notes":"Hot"}""",
            sent(CareChange.LogNight(night.copy(notes = "Hot"))),
        )
        assertEquals("""PUT care/sleep {"durationMinutes":450}""", sent(CareChange.LogNight(Night(minutes = 450))))
    }

    @Test
    fun `a day with nothing in it has no night, and times that do not parse are kept as they came`() = runBlocking {
        val empty =
            """{"water":{"totalMl":0,"targetMl":2500,"entries":[]},"habits":[],"reminders":[{"id":"r","label":"Tea",
            "timeOfDay":"later","daysOfWeek":[],"enabled":false,"due":false}],"checkedInToday":false,"waterWeek":[],
            "sleepWeek":[],"habitRate":0}"""
        server.answer(empty)
        val care = (repository.care() as Outcome.Ok).value
        assertNull(care.lastNight)
        assertEquals("later", care.reminders.single().time)
        assertEquals(false, care.hasWeek)
    }

    @Test
    fun `a refusal is told, and nothing is sent twice`() = runBlocking {
        server.answer("""{"error":{"code":"not_found","message":"Gone."}}""", code = 404)
        val outcome = repository.change(CareChange.UndoDrink("e1"))
        assertTrue((outcome as Outcome.Err).error is AppError.NotFound)
        assertEquals(1, server.requests)
    }
}
