package com.fernandocorreia.khepri.core.notifications.reminders

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fernandocorreia.khepri.core.common.ReminderChoice
import com.fernandocorreia.khepri.core.common.ReminderSchedule
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.TimedSession
import java.io.File
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class PhoneRemindersTest {
    @TempDir lateinit var dir: File

    private var now = Instant.parse("2026-10-07T08:00:00Z")
    private val signedIn =
        object : SignedInState {
            override val account = MutableStateFlow<String?>("ana")
        }
    private val alarms = FakeAlarms()
    private val notice = FakeNotice()
    private val clock =
        object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId): Clock = this

            override fun instant(): Instant = now
        }

    /** Tomorrow at 18:00, told at 17:45. */
    private val tomorrow = TimedSession.Dated("Lower A", LocalTime.of(18, 0), LocalDate.of(2026, 10, 8))
    private val told = Instant.parse("2026-10-08T17:45:00Z")
    private val weekly =
        TimedSession.Weekly("Full body", LocalTime.of(7, 30), DayOfWeek.FRIDAY, "plan-1", 2, "Goblet squat")

    private fun schedule(vararg sessions: TimedSession) = ReminderSchedule(sessions.toList(), ZoneOffset.UTC)

    private fun TestScope.store() =
        ReminderStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "reminders.preferences_pb") },
            { signedIn },
        )

    private fun test(block: suspend TestScope.(PhoneReminders) -> Unit) = runTest {
        block(PhoneReminders(store(), alarms, notice, clock))
    }

    @Test
    fun `sets the next reminder, and the one after it once it was told`() = test { reminders ->
        reminders.follow("ana", schedule(weekly, tomorrow))
        assertEquals(Alarm(told, Woken()), alarms.set)

        now = told
        reminders.woke(Woken(1))
        assertEquals(listOf(tomorrow), notice.shown.map { it.session })
        assertEquals(Alarm(Instant.parse("2026-10-09T07:15:00Z"), Woken()), alarms.set)
    }

    @Test
    fun `told once, however often the app is woken`() = test { reminders ->
        reminders.follow("ana", schedule(tomorrow))
        now = told
        repeat(3) { reminders.settle() }
        assertEquals(1, notice.shown.size)
        assertNull(alarms.set)
    }

    @Test
    fun `an early alarm waits again and keeps count`() = test { reminders ->
        reminders.follow("ana", schedule(tomorrow))
        now = told.minus(Duration.ofMinutes(40))
        reminders.woke(Woken(1))
        assertEquals(Alarm(told, Woken(1, now)), alarms.set)
        assertEquals(0, notice.shown.size)
    }

    @Test
    fun `with no alarm left it tells early, and not again at the moment itself`() = test { reminders ->
        alarms.ration = Ration(1)
        reminders.follow("ana", schedule(tomorrow))
        now = told.minus(Duration.ofMinutes(40))
        reminders.woke(Woken(1))
        assertEquals(1, notice.shown.size)

        reminders.follow("ana", schedule(tomorrow))
        now = told
        reminders.settle()
        assertEquals(1, notice.shown.size)
    }

    @Test
    fun `a restart after which Android counts the app as never used tells nothing`() = test { reminders ->
        alarms.ration = Ration(0)
        reminders.follow("ana", schedule(tomorrow, weekly))
        reminders.settle()
        assertEquals(Alarm(told, Woken()), alarms.set)
        now = told.minus(Duration.ofMinutes(30))
        reminders.settle()
        assertEquals(Alarm(told, Woken()), alarms.set)
        assertEquals(0, notice.shown.size)
    }

    @Test
    fun `what another account left behind goes, and one's own stays`() = test { reminders ->
        reminders.follow("ana", schedule(tomorrow))
        reminders.keepFor("ana")
        reminders.settle()
        assertEquals(told, alarms.set?.reminds)
        assertEquals(false, notice.isCleared)
        reminders.keepFor("ben")
        assertEquals(true, notice.isCleared)
        reminders.settle()
        assertNull(alarms.set)

        reminders.follow("ana", schedule(tomorrow))
        reminders.keepFor(null)
        reminders.settle()
        assertNull(alarms.set)
    }

    @Test
    fun `a clock set forward and back does not keep reminders away`() = test { reminders ->
        reminders.follow("ana", schedule(tomorrow))
        val right = now
        now = right.plus(Duration.ofDays(30))
        reminders.settle()
        assertNull(alarms.set)
        reminders.choose(ReminderChoice())
        now = right
        reminders.settle()
        assertEquals(told, alarms.set?.reminds)
        now = told
        reminders.woke(Woken(1))
        assertEquals(listOf(tomorrow), notice.shown.map { it.session })
    }

    @Test
    fun `with no alarm left but one a few minutes after the moment, it waits for that`() = test { reminders ->
        alarms.ration = Ration(1)
        reminders.follow("ana", schedule(tomorrow))
        now = told.minus(Duration.ofMinutes(57))
        reminders.woke(Woken(1))
        assertEquals(Alarm(told, Woken(1, now)), alarms.set)
        assertEquals(0, notice.shown.size)
        val first = now
        now = told.plus(Duration.ofMinutes(3))
        reminders.woke(Woken(2, first))
        assertEquals(listOf(tomorrow), notice.shown.map { it.session })
    }

    @Test
    fun `where the exact alarm is allowed an early one is never told`() = test { reminders ->
        alarms.ration = Ration(1)
        alarms.isExact = true
        reminders.follow("ana", schedule(tomorrow))
        now = told.minusSeconds(30)
        reminders.woke(Woken(1))
        assertEquals(0, notice.shown.size)
        now = told
        reminders.woke(Woken(1))
        assertEquals(1, notice.shown.size)
    }

    @Test
    fun `a phone that was off tells it until the session starts, and not after`() = test { reminders ->
        reminders.follow("ana", schedule(tomorrow))
        now = told.plus(Duration.ofMinutes(10))
        reminders.settle()
        assertEquals(1, notice.shown.size)

        reminders.follow("ana", schedule(weekly))
        now = Instant.parse("2026-10-09T09:00:00Z")
        reminders.settle()
        assertEquals(1, notice.shown.size)
        assertEquals(Instant.parse("2026-10-16T07:15:00Z"), alarms.set?.reminds)
    }

    @Test
    fun `a new schedule tells nothing that was due before it`() = test { reminders ->
        now = told.plus(Duration.ofMinutes(5))
        reminders.follow("ana", schedule(tomorrow))
        assertEquals(0, notice.shown.size)
        assertNull(alarms.set)
    }

    @Test
    fun `a longer lead tells nothing that it would have told already`() = test { reminders ->
        now = told.minus(Duration.ofMinutes(10))
        reminders.follow("ana", schedule(tomorrow))
        reminders.choose(ReminderChoice(leadMinutes = 30))
        assertEquals(0, notice.shown.size)
        assertNull(alarms.set)
    }

    @Test
    fun `switched off it sets nothing, and on again it needs no new schedule`() = test { reminders ->
        reminders.follow("ana", schedule(tomorrow))
        reminders.choose(ReminderChoice(enabled = false))
        assertNull(alarms.set)
        now = told
        reminders.settle()
        assertEquals(0, notice.shown.size)

        now = told.minus(Duration.ofHours(1))
        reminders.choose(ReminderChoice(leadMinutes = 5))
        assertEquals(told.plus(Duration.ofMinutes(10)), alarms.set?.reminds)
    }

    @Test
    fun `what was stored is enough after a restart`() {
        test { reminders ->
            reminders.choose(ReminderChoice(leadMinutes = 30))
            reminders.follow("ana", schedule(tomorrow, weekly))
        }
        alarms.cancel()
        signedIn.account.value = null
        test { reminders ->
            reminders.settle()
            assertEquals(told.minus(Duration.ofMinutes(15)), alarms.set?.reminds)
            now = Instant.parse("2026-10-09T07:00:00Z")
            reminders.woke(Woken(1))
            assertEquals(listOf(weekly), notice.shown.map { it.session })
        }
    }

    @Test
    fun `any sign-out takes the schedule, the alarm and what is on screen, and leaves the choice`() {
        SignOutReason.entries.forEach { reason ->
            test { reminders ->
                signedIn.account.value = "ana"
                notice.isCleared = false
                reminders.choose(ReminderChoice(leadMinutes = 30))
                reminders.follow("ana", schedule(tomorrow))
                signedIn.account.value = null
                reminders.afterLogout(reason)
                assertNull(alarms.set)
                assertEquals(true, notice.isCleared)
                reminders.settle()
                assertNull(alarms.set)
                assertEquals(ReminderChoice(leadMinutes = 30), reminders.choice.first())
            }
        }
    }

    @Test
    fun `an answer that comes after the sign-out changes nothing`() = test { reminders ->
        signedIn.account.value = "ben"
        reminders.follow("ana", schedule(tomorrow))
        assertNull(alarms.set)
    }

    @Test
    fun `on at a quarter of an hour until somebody chooses`() = test { reminders ->
        assertEquals(ReminderChoice(enabled = true, leadMinutes = 15), reminders.choice.first())
    }

    @Test
    fun `a file this build cannot read is nothing followed`() = runTest {
        val file = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "odd.preferences_pb") }
        file.updateData {
            it.toMutablePreferences().apply {
                this[stringPreferencesKey("followed")] =
                    """{"account":"ana","zone":"Mars/Base","dealtWith":0,"sessions":[]}"""
            }
        }
        assertNull(ReminderStore(file, { signedIn }).followed())
    }
}

internal data class Alarm(val reminds: Instant, val woken: Woken)

internal class FakeAlarms : ReminderAlarms {
    override var isExact = false
    override var ration = Ration(6)
    var set: Alarm? = null

    override fun set(now: Instant, reminds: Instant, woken: Woken) {
        set = Alarm(reminds, woken)
    }

    override fun cancel() {
        set = null
    }
}

internal class FakeNotice : ReminderNotice {
    val shown = mutableListOf<Reminder>()
    var isCleared = false

    override fun show(reminder: Reminder, now: Instant) {
        shown += reminder
    }

    override fun clear() {
        isCleared = true
    }
}
