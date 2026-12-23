package com.fernandocorreia.khepri.feature.workout.data.local

import android.database.SQLException
import com.fernandocorreia.khepri.core.database.workout.SessionToEnd
import com.fernandocorreia.khepri.core.database.workout.WorkoutSnapshots
import com.fernandocorreia.khepri.feature.workout.domain.model.OwedEnd
import com.fernandocorreia.khepri.feature.workout.domain.session.OwedEnds
import java.time.Duration
import javax.inject.Inject

/** With a disk that cannot be written an end is tried once and then forgotten. */
internal class RoomOwedEnds @Inject constructor(private val rows: WorkoutSnapshots) : OwedEnds {
    override suspend fun all(): List<OwedEnd> = onDisk { rows.toEnd() }.orEmpty().map { it.toOwed() }

    override suspend fun add(end: OwedEnd) {
        onDisk {
            rows.oweEnd { account ->
                SessionToEnd(
                    startedAt = end.startedAt,
                    accountId = account,
                    sessionId = end.sessionId,
                    endedAt = end.endedAt,
                    movingSeconds = end.moving.seconds,
                    discarded = end.discarded,
                    cancelled = end.cancelled,
                )
            }
        }
    }

    override suspend fun remove(end: OwedEnd) {
        onDisk { rows.ended(end.startedAt) }
    }
}

private fun SessionToEnd.toOwed() =
    OwedEnd(sessionId, startedAt, endedAt, Duration.ofSeconds(movingSeconds), discarded, cancelled)

internal suspend fun <T> onDisk(work: suspend () -> T): T? =
    try {
        work()
    } catch (expected: SQLException) {
        null
    }
