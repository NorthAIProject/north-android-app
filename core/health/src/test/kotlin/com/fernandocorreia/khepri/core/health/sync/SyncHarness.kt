package com.fernandocorreia.khepri.core.health.sync

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.fernandocorreia.khepri.core.api.endpoint.HealthApi
import com.fernandocorreia.khepri.core.api.model.BloodPressureInputDto
import com.fernandocorreia.khepri.core.api.model.HealthSyncRequestDto
import com.fernandocorreia.khepri.core.api.model.HealthSyncResultDto
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.OnboardingGateway
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.health.HealthKind
import com.fernandocorreia.khepri.core.health.background.BackgroundSync
import com.fernandocorreia.khepri.core.health.background.HealthChanges
import com.fernandocorreia.khepri.core.health.background.HealthWork
import com.fernandocorreia.khepri.core.health.read.DayTotals
import com.fernandocorreia.khepri.core.health.read.FakeHealthRecords
import com.fernandocorreia.khepri.core.health.read.HealthReadException
import com.fernandocorreia.khepri.core.health.read.HealthReader
import com.fernandocorreia.khepri.core.health.read.HealthTotal
import com.fernandocorreia.khepri.core.health.read.Written
import com.fernandocorreia.khepri.core.health.send.HealthUploader
import com.fernandocorreia.khepri.core.model.AccountProfile
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.io.TempDir
import retrofit2.Response

/** An account and its phone, with everything around the sync faked. */
internal abstract class SyncHarness {
    @TempDir lateinit var dir: File
    protected val today = LocalDate.of(2026, 9, 20)
    protected val noon: Instant = today.atTime(12, 0).toInstant(ZoneOffset.UTC)
    protected var now = noon
    protected val records = FakeHealthRecords()
    protected val api = FakeHealthApi()
    protected val bus = FakeDataChangeBus()
    protected val changes = FakeHealthChanges()
    protected val work = FakeHealthWork()
    protected var inFront = true
    protected val signedIn = FakeSignedIn()

    protected inner class Phone(test: TestScope) {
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
        private val transfer =
            HealthTransfer(
                records,
                HealthReader(records, DayTotals(records), clock),
                HealthUploader(api),
                store,
                { inFront },
                changes,
                work,
                clock,
            )
        private val runs = SyncRuns(transfer, store, signedIn, bus, scope)
        val sync =
            HealthSync(
                records,
                changes,
                runs,
                HealthUploader(api),
                store,
                signedIn,
                wizard,
                AccountWrites(scope),
                bus,
                work,
            )

        /** What the worker runs. */
        val background = BackgroundSync(signedIn, runs, work)

        suspend fun link() = sync.link.first()
    }

    protected val wizard = FakeWizard()

    protected fun walk(day: LocalDate = today) {
        val start = day.atTime(8, 0).toInstant(ZoneOffset.UTC)
        records.written += Written(HealthTotal.Steps, 1000.0, start, start.plus(Duration.ofHours(1)))
    }

    /** The first day the last sync read. */
    protected fun firstDay(): LocalDate = records.asked.minOf { it.first }.atZone(ZoneOffset.UTC).toLocalDate()

    /** The system's screen, on a phone where nothing was allowed before. */
    protected suspend fun Phone.askInWizard(allows: Set<HealthKind>) {
        records.allowed = emptySet()
        sync.askInOnboarding()
        records.allowed = allows
    }

    protected suspend fun Phone.on() = assertEquals(Outcome.Ok(true), sync.answered(switchOn = true))

    protected fun test(body: suspend TestScope.(Phone) -> Unit) = runTest { body(Phone(this)) }
}

internal class FakeSignedIn : SignedInState {
    override val account = MutableStateFlow<String?>("ana")
}

internal class FakeWizard : OnboardingGateway {
    var profile: AccountProfile? = null

    override fun onboardingProfile() = profile

    override fun answersKept(userId: String) = error("not used")

    override suspend fun answersSaved(userId: String) = error("not used")

    override suspend fun onboardingDone(userId: String) = error("not used")
}

/** Health Connect in the background, and what changed there. */
internal class FakeHealthChanges : HealthChanges {
    override var canRead = false
    var allowed = false
    var isNew = true
    var fails = false

    /** Health Connect refuses the question, whatever the mark. */
    var refuses = false

    /** The marks taken, by the kinds they are for. */
    val marks = mutableListOf<Set<HealthKind>>()

    /** The marks asked from. */
    val askedFrom = mutableListOf<String>()

    override suspend fun mayRead() = canRead && allowed

    override suspend fun mark(kinds: Set<HealthKind>): String {
        if (fails) throw HealthReadException(IllegalStateException())
        marks += kinds
        return "mark ${marks.size}"
    }

    override suspend fun anySince(mark: String): Boolean {
        askedFrom += mark
        if (refuses) throw HealthReadException(IllegalStateException())
        return isNew
    }
}

internal class FakeHealthWork : HealthWork {
    var isKept = false

    override fun keep() {
        isKept = true
    }

    override fun cancel() {
        isKept = false
    }
}

internal class FakeHealthApi : HealthApi {
    val sent = mutableListOf<HealthSyncRequestDto>()
    var deletes = 0
    var failure: Int? = null
    var onSend: suspend () -> Unit = {}
    var onForget: suspend () -> Unit = {}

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
        onForget()
        failure?.let {
            return Response.error(it, "".toResponseBody())
        }
        deletes++
        return Response.success(204, Unit)
    }

    override suspend fun recordBloodPressure(bloodPressureInputDto: BloodPressureInputDto) = error("not used")
}
