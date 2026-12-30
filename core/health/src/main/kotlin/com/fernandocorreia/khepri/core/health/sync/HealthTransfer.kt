package com.fernandocorreia.khepri.core.health.sync

import com.fernandocorreia.khepri.core.api.model.HealthSyncRequestDto
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthSyncEnd
import com.fernandocorreia.khepri.core.health.HealthKind
import com.fernandocorreia.khepri.core.health.background.HealthChanges
import com.fernandocorreia.khepri.core.health.background.HealthWork
import com.fernandocorreia.khepri.core.health.permissions
import com.fernandocorreia.khepri.core.health.read.HealthReadException
import com.fernandocorreia.khepri.core.health.read.HealthReader
import com.fernandocorreia.khepri.core.health.read.HealthRecords
import com.fernandocorreia.khepri.core.health.read.answered
import com.fernandocorreia.khepri.core.health.send.HealthPayload
import com.fernandocorreia.khepri.core.health.send.HealthUploader
import com.fernandocorreia.khepri.core.health.send.Sent
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.map
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** One sync from beginning to end: how far back it reads, and what makes it count. */
internal class HealthTransfer
@Inject
constructor(
    private val records: HealthRecords,
    private val reader: HealthReader,
    private val uploader: HealthUploader,
    private val store: HealthSyncStore,
    private val inFront: InFront,
    private val changes: HealthChanges,
    private val work: HealthWork,
    private val clock: Clock,
) {
    /**
     * Throws `HealthReadException`. Once [halted] says so, sends no further batch and leaves the last sync as it was.
     * [inBackground], it may begin without the app in front, if the person allowed that, and ends early when nothing is
     * new. It also keeps the hourly work while that can do something, and cancels it once it cannot.
     */
    suspend fun run(account: String, inBackground: Boolean, halted: () -> Boolean): Outcome<HealthSyncEnd> {
        val before = store.record(account).first()
        return if (!before.enabled || records.availability != HealthAvailability.Available) {
            if (inBackground) work.cancel()
            Outcome.Ok(HealthSyncEnd.Off)
        } else {
            begin(account, before, inBackground, halted)
        }
    }

    private suspend fun begin(
        account: String,
        before: SyncRecord,
        inBackground: Boolean,
        halted: () -> Boolean,
    ): Outcome<HealthSyncEnd> {
        val mayLeave = answered { changes.mayRead() }
        val mayRead = inFront.now() || (inBackground && mayLeave)
        val granted = if (mayRead) answered { records.granted() } else null
        if (mayLeave && granted?.isEmpty() != true) work.keep() else work.cancel()
        val began = clock.instant()
        return when {
            granted == null -> Outcome.Ok(HealthSyncEnd.Interrupted)
            granted.isEmpty() -> Outcome.Ok(HealthSyncEnd.NothingAllowed)
            inBackground && !isAnythingNew(before, granted) ->
                store.update(account) { it.copy(lastAt = began.toEpochMilli()) }.map { HealthSyncEnd.Done }
            else -> readAndSend(account, before, granted, halted)
        }
    }

    /**
     * One call instead of the days read again. Something allowed since is new, whatever the mark says, and a question
     * without an answer is a yes: the mark is replaced only by a sync that reads.
     */
    private suspend fun isAnythingNew(before: SyncRecord, granted: Set<HealthKind>): Boolean =
        before.mark == null ||
            before.synced != granted.permissions() ||
            try {
                answered { changes.anySince(before.mark) }
            } catch (expected: HealthReadException) {
                true
            }

    private suspend fun readAndSend(
        account: String,
        before: SyncRecord,
        granted: Set<HealthKind>,
        halted: () -> Boolean,
    ): Outcome<HealthSyncEnd> {
        val began = clock.instant()
        val zone = clock.zone
        // Before the read: what is written during it is new the next time.
        val mark = markAt(granted)
        val first = firstDay(before, granted, began.atZone(zone).toLocalDate())
        val snapshot = answered { reader.read(first, granted) }
        // Asked again: either can end during the read, and what came after it may be missing without a word.
        if (!inFront.now() && !answered { changes.mayRead() }) return Outcome.Ok(HealthSyncEnd.Interrupted)
        return when (val sent = send(HealthPayload.requests(snapshot, zone), halted)) {
            is Outcome.Err -> sent
            is Outcome.Ok ->
                sent.value?.let { done ->
                    store
                        .update(account) {
                            it.copy(
                                synced = granted.permissions(),
                                lastAt = began.toEpochMilli(),
                                readings = done.readings,
                                workouts = done.workouts,
                                mark = mark,
                            )
                        }
                        .map { HealthSyncEnd.Done }
                } ?: Outcome.Ok(HealthSyncEnd.Off)
        }
    }

    /** Null without one: only the next background run asks for it, and then reads. */
    private suspend fun markAt(granted: Set<HealthKind>): String? =
        try {
            answered { changes.mark(granted) }
        } catch (expected: HealthReadException) {
            null
        }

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
    }
}
