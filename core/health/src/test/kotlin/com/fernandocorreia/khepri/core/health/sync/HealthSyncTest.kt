package com.fernandocorreia.khepri.core.health.sync

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.fernandocorreia.khepri.core.api.endpoint.HealthApi
import com.fernandocorreia.khepri.core.api.model.BloodPressureInputDto
import com.fernandocorreia.khepri.core.api.model.HealthSyncRequestDto
import com.fernandocorreia.khepri.core.api.model.HealthSyncResultDto
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.HEALTH_UNREADABLE
import com.fernandocorreia.khepri.core.common.HealthAccess
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthLink
import com.fernandocorreia.khepri.core.common.HealthSyncEnd
import com.fernandocorreia.khepri.core.common.HealthSyncReport
import com.fernandocorreia.khepri.core.common.OnboardingGateway
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.health.HealthKind
import com.fernandocorreia.khepri.core.health.read.DayTotals
import com.fernandocorreia.khepri.core.health.read.FakeHealthRecords
import com.fernandocorreia.khepri.core.health.read.HealthReader
import com.fernandocorreia.khepri.core.health.read.HealthTotal
import com.fernandocorreia.khepri.core.health.read.PressureReading
import com.fernandocorreia.khepri.core.health.read.Written
import com.fernandocorreia.khepri.core.health.send.HealthUploader
import com.fernandocorreia.khepri.core.model.AccountProfile
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import retrofit2.Response

/** iOS `HealthSyncTests`, and what a phone that changes hands or leaves the app half way adds. */
class HealthSyncTest {
    @TempDir lateinit var dir: File
    private val today = LocalDate.of(2026, 9, 20)
    private val noon: Instant = today.atTime(12, 0).toInstant(ZoneOffset.UTC)
    private var now = noon
    private val records = FakeHealthRecords()
    private val api = FakeHealthApi()
    private val bus = FakeDataChangeBus()
    private var inFront = true
    private val signedIn =
        object : SignedInState {
            override val account = MutableStateFlow<String?>("ana")
        }

    private inner class Phone(test: TestScope) {
        val scope = CoroutineScope(test.coroutineContext + SupervisorJob(test.backgroundScope.coroutineContext.job))
        val store =
            HealthSyncStore(
                PreferenceDataStoreFactory.create(scope = test.backgroundScope) { File(dir, "h.preferences_pb") }
            ) {
                signedIn
            }
        private val clock =
            object : Clock() {
                override fun instant() = now

                override fun getZone(): ZoneId = ZoneOffset.UTC

                override fun withZone(zone: ZoneId): Clock = error("not used")
            }
        val sync =
            HealthSync(
                records,
                HealthTransfer(
                    records,
                    HealthReader(records, DayTotals(records), clock),
                    HealthUploader(api),
                    store,
                    { inFront },
                    clock,
                ),
                HealthUploader(api),
                store,
                signedIn,
                wizard,
                AccountWrites(scope),
                bus,
                scope,
            )

        suspend fun link() = sync.link.first()
    }

    private val wizard =
        object : OnboardingGateway {
            var profile: AccountProfile? = null

            override fun onboardingProfile() = profile

            override fun answersKept(userId: String) = error("not used")

            override suspend fun answersSaved(userId: String) = error("not used")

            override suspend fun onboardingDone(userId: String) = error("not used")
        }

    private fun walk(day: LocalDate = today) {
        val start = day.atTime(8, 0).toInstant(ZoneOffset.UTC)
        records.written += Written(HealthTotal.Steps, 1000.0, start, start.plus(Duration.ofHours(1)))
    }

    /** The first day the last sync read. */
    private fun firstDay(): LocalDate = records.asked.minOf { it.first }.atZone(ZoneOffset.UTC).toLocalDate()

    /** The system's screen, on a phone where nothing was allowed before. */
    private suspend fun Phone.askInWizard(allows: Set<HealthKind>) {
        records.allowed = emptySet()
        sync.askInOnboarding()
        records.allowed = allows
    }

    private suspend fun Phone.on() = assertEquals(Outcome.Ok(true), sync.answered(switchOn = true))

    private fun test(body: suspend TestScope.(Phone) -> Unit) = runTest { body(Phone(this)) }

    @Test
    fun `the first sync reads thirty whole days, and each later one from two days before the last`() = test { phone ->
        phone.on()
        assertEquals(Outcome.Ok(HealthSyncEnd.Done), phone.sync.sync())
        assertEquals(today.minusDays(29), firstDay())
        records.asked.clear()
        now = noon.plus(Duration.ofDays(5))
        phone.sync.sync()
        assertEquals(today.minusDays(2), firstDay())
    }

    @Test
    fun `a kind allowed since brings its thirty days, once`() = test { phone ->
        records.allowed = setOf(HealthKind.Steps)
        phone.on()
        phone.sync.sync()
        records.allowed += HealthKind.Hydration
        records.asked.clear()
        phone.sync.sync()
        assertEquals(today.minusDays(29), firstDay())
        records.asked.clear()
        phone.sync.sync()
        assertEquals(today.minusDays(2), firstDay())
    }

    @Test
    fun `a clock set back does not read the wrong way round`() = test { phone ->
        phone.on()
        phone.sync.sync()
        now = noon.minus(Duration.ofDays(10))
        records.asked.clear()
        assertEquals(Outcome.Ok(HealthSyncEnd.Done), phone.sync.sync())
        assertEquals(today.minusDays(12), firstDay())
    }

    @Test
    fun `off, or without Health Connect, nothing is read`() = test { phone ->
        assertEquals(Outcome.Ok(HealthSyncEnd.Off), phone.sync.sync())
        phone.on()
        records.availability = HealthAvailability.NeedsInstall
        assertEquals(Outcome.Ok(HealthSyncEnd.Off), phone.sync.sync())
        assertEquals(0, records.calls)
        assertTrue(bus.emitted.isEmpty())
    }

    @Test
    fun `the report adds up every batch, and Today hears of it`() = test { phone ->
        (0L until 30L).forEach { walk(today.minusDays(it)) }
        phone.on()
        phone.sync.sync()
        assertEquals(30, api.sent.sumOf { it.readings.orEmpty().size })
        assertEquals(HealthLink(enabled = true, HealthSyncReport(noon, readings = 30, workouts = 0)), phone.link())
        assertEquals(listOf(DataScope.Day, DataScope.Training), bus.emitted)
    }

    @Test
    fun `nothing to send makes no request and still counts as a sync`() = test { phone ->
        phone.on()
        assertEquals(Outcome.Ok(HealthSyncEnd.Done), phone.sync.sync())
        assertTrue(api.sent.isEmpty())
        assertEquals(HealthSyncReport(noon, 0, 0), phone.link().lastSync)
    }

    @Test
    fun `coming forward syncs and tells no screen, unless a person is waiting for it too`() = test { phone ->
        walk()
        phone.on()
        phone.sync.sync()
        bus.emitted.clear()
        api.sent.clear()
        phone.sync.refresh()
        testScheduler.advanceUntilIdle()
        assertEquals(1, api.sent.size)
        assertTrue(bus.emitted.isEmpty())

        val hold = CompletableDeferred<Unit>()
        api.onSend = { hold.await() }
        phone.sync.refresh()
        runCurrent()
        val person = async { phone.sync.sync() }
        runCurrent()
        hold.complete(Unit)
        assertEquals(Outcome.Ok(HealthSyncEnd.Done), person.await())
        assertEquals(listOf(DataScope.Day, DataScope.Training), bus.emitted)
        assertEquals(2, api.sent.size, "joined, not repeated")
    }

    @Test
    fun `leaving the screen that asked does not stop the sync`() = test { phone ->
        walk()
        phone.on()
        val hold = CompletableDeferred<Unit>()
        api.onSend = { hold.await() }
        val screen = launch { phone.sync.sync() }
        testScheduler.advanceUntilIdle()
        screen.cancel()
        hold.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertEquals(noon, phone.link().lastSync?.at)
        assertEquals(listOf(DataScope.Day, DataScope.Training), bus.emitted)
    }

    @Test
    fun `leaving the app during the read sends nothing and does not move the last sync`() = test { phone ->
        walk()
        phone.on()
        records.onCall = { inFront = false }
        assertEquals(Outcome.Ok(HealthSyncEnd.Interrupted), phone.sync.sync())
        assertTrue(api.sent.isEmpty())
        assertEquals(HealthLink(enabled = true), phone.link())
    }

    @Test
    fun `a read or an upload that fails does not move the last sync`() = test { phone ->
        walk()
        phone.on()
        api.failure = 500
        assertTrue((phone.sync.sync() as Outcome.Err).error is AppError.Server)
        api.failure = null
        records.fails = IllegalStateException("gone")
        assertEquals(Outcome.Err(AppError.Refused(HEALTH_UNREADABLE, null)), phone.sync.sync())
        assertEquals(HealthLink(enabled = true), phone.link())
        assertTrue(bus.emitted.isEmpty())
    }

    @Test
    fun `nothing allowed keeps it off, and everything taken away later is not a sync`() = test { phone ->
        records.allowed = emptySet()
        assertEquals(Outcome.Ok(false), phone.sync.answered(switchOn = true))
        assertFalse(phone.link().enabled)
        records.allowed = setOf(HealthKind.Steps)
        phone.on()
        phone.sync.sync()
        val before = phone.link()
        records.allowed = emptySet()
        now = noon.plus(Duration.ofDays(1))
        assertEquals(Outcome.Ok(HealthSyncEnd.NothingAllowed), phone.sync.sync())
        assertEquals(before, phone.link())
    }

    @Test
    fun `new data is what the person was never asked about, not what they refused`() = test { phone ->
        records.phoneHas = HealthKind.entries.toSet() - HealthKind.Mindfulness
        records.allowed = setOf(HealthKind.Steps)
        phone.on()
        assertFalse(HealthKind.Mindfulness.permission in phone.sync.wanted())
        assertEquals(Outcome.Ok(HealthAccess(anythingAllowed = true, hasNewKinds = false)), phone.sync.access())
        records.phoneHas = HealthKind.entries.toSet()
        assertEquals(Outcome.Ok(HealthAccess(anythingAllowed = true, hasNewKinds = true)), phone.sync.access())
        phone.on()
        assertEquals(Outcome.Ok(HealthAccess(anythingAllowed = true, hasNewKinds = false)), phone.sync.access())
    }

    @Test
    fun `stopping keeps the last sync, and what was under way ends`() = test { phone ->
        walk()
        phone.on()
        phone.sync.sync()
        val hold = CompletableDeferred<Unit>()
        api.onSend = { hold.await() }
        val under = async { phone.sync.sync() }
        testScheduler.advanceUntilIdle()
        assertEquals(Outcome.Ok(Unit), phone.sync.stop())
        assertEquals(Outcome.Err(AppError.SignedOut), under.await())
        assertEquals(HealthLink(enabled = false, HealthSyncReport(noon, 1, 0)), phone.link())
        assertEquals(0, api.deletes)
    }

    @Test
    fun `deleting waits for the request on its way, then forgets everything`() = test { phone ->
        walk()
        phone.on()
        val hold = CompletableDeferred<Unit>()
        api.onSend = { hold.await() }
        val under = async { phone.sync.sync() }
        testScheduler.advanceUntilIdle()
        val delete = async { phone.sync.stopAndDelete() }
        testScheduler.advanceUntilIdle()
        assertEquals(0, api.deletes)
        assertEquals(Outcome.Ok(HealthSyncEnd.Off), phone.sync.sync(), "no sync begins while it stops")
        hold.complete(Unit)
        under.await()
        assertEquals(Outcome.Ok(Unit), delete.await())
        assertEquals(1, api.deletes)
        assertEquals(HealthLink(), phone.link())
        assertEquals(DataScope.Day, bus.emitted.last(), "screens let go of what was deleted")
    }

    @Test
    fun `a sync in batches sends no further one once it is told to stop`() = test { phone ->
        val morning = today.atTime(8, 0).toInstant(ZoneOffset.UTC)
        records.bloodPressure = List(1_001) { PressureReading(morning.plusSeconds(it.toLong()), 120.0, 80.0) }
        phone.on()
        val hold = CompletableDeferred<Unit>()
        api.onSend = { hold.await() }
        val under = async { phone.sync.sync() }
        runCurrent()
        val delete = async { phone.sync.stopAndDelete() }
        runCurrent()
        hold.complete(Unit)
        assertEquals(Outcome.Ok(HealthSyncEnd.Off), under.await())
        assertEquals(Outcome.Ok(Unit), delete.await())
        assertEquals(1, api.sent.size, "of two")
    }

    @Test
    fun `allowed in the wizard, the first sync begins once the account is signed in`() = test { phone ->
        walk()
        signedIn.account.value = null
        wizard.profile = AccountProfile("cleo", "Cleo")
        phone.askInWizard(allows = HealthKind.entries.toSet())
        assertEquals(Outcome.Ok(Unit), phone.sync.answeredInOnboarding("cleo"))
        phone.sync.refresh()
        runCurrent()
        assertTrue(api.sent.isEmpty(), "nobody is signed in yet")
        wizard.profile = null
        signedIn.account.value = "cleo"
        phone.sync.refresh()
        runCurrent()
        assertEquals(1, api.sent.size)
        assertEquals(listOf(DataScope.Day, DataScope.Training), bus.emitted, "the screens loaded before it")
        assertEquals(Outcome.Ok(HealthAccess(anythingAllowed = true, hasNewKinds = false)), phone.sync.access())
    }

    @Test
    fun `what somebody else allowed on this phone is not the next account's yes`() = test { phone ->
        signedIn.account.value = null
        wizard.profile = AccountProfile("cleo", "Cleo")
        // All of it: Android shows no screen. Part of it: the person closes the screen.
        for (before in listOf(HealthKind.entries.toSet(), setOf(HealthKind.Steps))) {
            records.allowed = before
            assertEquals(phone.sync.wanted(), phone.sync.askInOnboarding())
            assertEquals(Outcome.Ok(Unit), phone.sync.answeredInOnboarding("cleo"))
            assertFalse(phone.store.record("cleo").first().enabled, "$before")
        }
        records.allowed += HealthKind.Sleep
        phone.sync.answeredInOnboarding("cleo")
        assertTrue(phone.store.record("cleo").first().enabled)
    }

    @Test
    fun `sent back to the wizard while signed in, the sync begins with the answer`() = test { phone ->
        walk()
        wizard.profile = AccountProfile("ana", "Ana")
        phone.askInWizard(allows = setOf(HealthKind.Steps))
        phone.sync.answeredInOnboarding("ana")
        testScheduler.advanceUntilIdle()
        assertEquals(1, api.sent.size)
    }

    @Test
    fun `Health Connect that does not say what is allowed keeps nobody waiting`() = test { phone ->
        val silent = Outcome.Err(AppError.Refused(HEALTH_UNREADABLE, null))
        records.onGranted = { awaitCancellation() }
        assertEquals(silent, phone.sync.access())
        assertEquals(silent, phone.sync.answered(switchOn = false))
        wizard.profile = AccountProfile("ana", "Ana")
        assertEquals(phone.sync.wanted(), phone.sync.askInOnboarding())
        assertEquals(30_000, testScheduler.currentTime, "ten seconds for each of the three")
        // Not known before, so not known to be new.
        records.onGranted = {}
        assertEquals(Outcome.Ok(Unit), phone.sync.answeredInOnboarding("ana"))
        assertFalse(phone.link().enabled)
        phone.askInWizard(allows = HealthKind.entries.toSet())
        records.onGranted = { awaitCancellation() }
        assertEquals(silent, phone.sync.answeredInOnboarding("ana"))
        assertFalse(phone.link().enabled)
    }

    @Test
    fun `nothing allowed in the wizard leaves the sync off, and an answer for somebody else is dropped`() =
        test { phone ->
            signedIn.account.value = null
            wizard.profile = AccountProfile("cleo", "Cleo")
            assertEquals(Outcome.Err(AppError.SignedOut), phone.sync.answeredInOnboarding("bea"))
            phone.askInWizard(allows = emptySet())
            assertEquals(Outcome.Ok(Unit), phone.sync.answeredInOnboarding("cleo"))
            signedIn.account.value = "cleo"
            assertEquals(HealthLink(), phone.link())
            signedIn.account.value = "bea"
            records.allowed = setOf(HealthKind.Steps)
            assertEquals(Outcome.Ok(HealthAccess(anythingAllowed = true, hasNewKinds = true)), phone.sync.access())
        }

    @Test
    fun `an answer to a screen that only reads is remembered, and sends nothing`() = test { phone ->
        walk()
        assertEquals(Outcome.Ok(true), phone.sync.answered(switchOn = false))
        assertEquals(HealthLink(), phone.link())
        assertEquals(Outcome.Ok(HealthAccess(anythingAllowed = true, hasNewKinds = false)), phone.sync.access())
        assertEquals(Outcome.Ok(HealthSyncEnd.Off), phone.sync.sync())
        assertTrue(api.sent.isEmpty())
        phone.on()
        phone.sync.answered(switchOn = false)
        assertTrue(phone.link().enabled, "and switches nothing off")
    }

    @Test
    fun `Health Connect that never answers fails the sync, and the next one can begin`() = test { phone ->
        walk()
        phone.on()
        records.onCall = { awaitCancellation() }
        assertEquals(Outcome.Err(AppError.Refused(HEALTH_UNREADABLE, null)), phone.sync.sync())
        records.onCall = {}
        assertEquals(Outcome.Ok(HealthSyncEnd.Done), phone.sync.sync())
    }

    @Test
    fun `a delete that fails leaves it on`() = test { phone ->
        phone.on()
        phone.sync.sync()
        val before = phone.link()
        api.failure = 500
        assertTrue(phone.sync.stopAndDelete() is Outcome.Err)
        assertEquals(before, phone.link())
        assertTrue(before.enabled)
    }

    @Test
    fun `another account starts from nothing, and an expired session goes on where it was`() = test { phone ->
        phone.on()
        phone.sync.sync()
        phone.store.afterLogout(SignOutReason.Unauthorized)
        signedIn.account.value = "bea"
        assertEquals(HealthLink(), phone.link())
        assertEquals(Outcome.Ok(HealthSyncEnd.Off), phone.sync.sync())
        signedIn.account.value = "ana"
        assertTrue(phone.link().enabled)
        phone.store.afterLogout(SignOutReason.Explicit)
        assertEquals(HealthLink(), phone.link())
    }

    @Test
    fun `a sync that outlives its account writes nothing`() = test { phone ->
        walk()
        phone.on()
        api.onSend = { signedIn.account.value = "bea" }
        assertEquals(Outcome.Err(AppError.SignedOut), phone.sync.sync())
        assertEquals(HealthLink(), phone.link())
        signedIn.account.value = "ana"
        assertEquals(null, phone.link().lastSync)
        assertTrue(bus.emitted.isEmpty())
    }

    @Test
    fun `a sign-out in the middle ends the sync, and the next account can begin its own`() = test { phone ->
        walk()
        phone.on()
        val hold = CompletableDeferred<Unit>()
        api.onSend = { hold.await() }
        val under = async { phone.sync.sync() }
        testScheduler.advanceUntilIdle()
        phone.scope.coroutineContext.job.cancelChildren()
        assertEquals(Outcome.Err(AppError.SignedOut), under.await())
        signedIn.account.value = "bea"
        api.onSend = {}
        phone.on()
        assertEquals(Outcome.Ok(HealthSyncEnd.Done), phone.sync.sync())
    }

    @Test
    fun `signed out, nothing answers`() = test { phone ->
        signedIn.account.value = null
        assertEquals(HealthLink(), phone.link())
        assertEquals(Outcome.Err(AppError.SignedOut), phone.sync.answered(switchOn = true))
        assertEquals(Outcome.Err(AppError.SignedOut), phone.sync.stopAndDelete())
        assertEquals(Outcome.Ok(HealthSyncEnd.Off), phone.sync.sync())
        assertEquals(0, api.deletes)
    }
}

private class FakeHealthApi : HealthApi {
    val sent = mutableListOf<HealthSyncRequestDto>()
    var deletes = 0
    var failure: Int? = null
    var onSend: suspend () -> Unit = {}

    override suspend fun syncHealth(healthSyncRequestDto: HealthSyncRequestDto): Response<HealthSyncResultDto> {
        failure?.let {
            return Response.error(it, "".toResponseBody())
        }
        sent += healthSyncRequestDto
        onSend()
        return Response.success(
            HealthSyncResultDto(
                healthSyncRequestDto.readings.orEmpty().size,
                healthSyncRequestDto.workouts.orEmpty().size,
            )
        )
    }

    override suspend fun forgetHealth(source: HealthApi.SourceForgetHealth?): Response<Unit> {
        failure?.let {
            return Response.error(it, "".toResponseBody())
        }
        deletes++
        return Response.success(204, Unit)
    }

    override suspend fun recordBloodPressure(bloodPressureInputDto: BloodPressureInputDto) = error("not used")
}
