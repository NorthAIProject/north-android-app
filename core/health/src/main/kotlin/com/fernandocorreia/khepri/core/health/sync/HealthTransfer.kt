package com.fernandocorreia.khepri.core.health.sync

import com.fernandocorreia.khepri.core.api.model.HealthSyncRequestDto
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthSyncEnd
import com.fernandocorreia.khepri.core.health.HealthKind
import com.fernandocorreia.khepri.core.health.permissions
import com.fernandocorreia.khepri.core.health.read.HealthReadException
import com.fernandocorreia.khepri.core.health.read.HealthReader
import com.fernandocorreia.khepri.core.health.read.HealthRecords
import com.fernandocorreia.khepri.core.health.send.HealthPayload
import com.fernandocorreia.khepri.core.health.send.HealthUploader
import com.fernandocorreia.khepri.core.health.send.Sent
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.map
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeoutException
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** One sync from beginning to end: how far back it reads, and what makes it count. */
internal class HealthTransfer
@Inject
constructor(
    private val records: HealthRecords,
    private val reader: HealthReader,
    private val uploader: HealthUploader,
    private val store: HealthSyncStore,
    private val inFront: InFront,
    private val clock: Clock,
) {
    /**
     * Throws `HealthReadException`. Once [halted] says so, sends no further batch and leaves the last sync as it was.
     */
    suspend fun run(account: String, halted: () -> Boolean): Outcome<HealthSyncEnd> {
        val before = store.record(account).first()
        return when {
            !before.enabled || records.availability != HealthAvailability.Available -> Outcome.Ok(HealthSyncEnd.Off)
            !inFront.now() -> Outcome.Ok(HealthSyncEnd.Interrupted)
            else -> {
                val granted = answered { records.granted() }
                if (granted.isEmpty()) Outcome.Ok(HealthSyncEnd.NothingAllowed)
                else readAndSend(account, before, granted, halted)
            }
        }
    }

    private suspend fun readAndSend(
        account: String,
        before: SyncRecord,
        granted: Set<HealthKind>,
        halted: () -> Boolean,
    ): Outcome<HealthSyncEnd> {
        val began = clock.instant()
        val zone = clock.zone
        val first = firstDay(before, granted, began.atZone(zone).toLocalDate())
        val snapshot = answered { reader.read(first, granted) }
        if (!inFront.now()) return Outcome.Ok(HealthSyncEnd.Interrupted)
        return when (val sent = send(HealthPayload.requests(snapshot, zone), halted)) {
            is Outcome.Err -> sent
            is Outcome.Ok -> sent.value?.let { keep(account, it, granted, began) } ?: Outcome.Ok(HealthSyncEnd.Off)
        }
    }

    /** A call that never returns would keep every later sync, and a delete, waiting for it. */
    private suspend fun <T : Any> answered(read: suspend () -> T): T =
        withTimeoutOrNull(PATIENCE) { read() } ?: throw HealthReadException(TimeoutException())

    private suspend fun keep(account: String, sent: Sent, granted: Set<HealthKind>, at: Instant) =
        store
            .update(account) {
                it.copy(
                    synced = granted.permissions(),
                    lastAt = at.toEpochMilli(),
                    readings = sent.readings,
                    workouts = sent.workouts,
                )
            }
            .map { HealthSyncEnd.Done }

    /** What the server took, or null when it was [halted] on the way. */
    private suspend fun send(requests: List<HealthSyncRequestDto>, halted: () -> Boolean): Outcome<Sent?> =
        requests.fold<_, Outcome<Sent?>>(Outcome.Ok(Sent(0, 0))) { soFar, request ->
            val sent = (soFar as? Outcome.Ok)?.value
            when {
                sent == null -> soFar
                halted() -> Outcome.Ok(null)
                else -> uploader.send(request).map { Sent(sent.readings + it.readings, sent.workouts + it.workouts) }
            }
        }

    /**
     * Two days before the last sync, for a watch that hands its data over late. The first time, and once more when a
     * kind of data was allowed since, whose past would otherwise never arrive, [FIRST_DAYS] whole days with today:
     * Health Connect stops 30 days before it was first allowed, in the middle of a day, and half a day's steps are not
     * a day's.
     */
    private fun firstDay(before: SyncRecord, granted: Set<HealthKind>, today: LocalDate): LocalDate {
        val everything = today.minusDays(FIRST_DAYS - 1)
        val last = before.last?.atZone(clock.zone)?.toLocalDate() ?: return everything
        val usual = minOf(last, today).minusDays(OVERLAP_DAYS)
        return if (before.synced.containsAll(granted.permissions())) usual else minOf(usual, everything)
    }

    private companion object {
        const val FIRST_DAYS = 30L
        const val OVERLAP_DAYS = 2L
        val PATIENCE = 2.minutes
    }
}
