package com.fernandocorreia.khepri.core.health.read

import com.fernandocorreia.khepri.core.common.HEALTH_UNREADABLE
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import java.util.concurrent.TimeoutException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.withTimeoutOrNull

private val PATIENCE = 2.minutes

/** A call that never returns would keep whatever waits for it waiting: it ends as a [HealthReadException]. */
internal suspend fun <T : Any> answered(within: Duration = PATIENCE, read: suspend () -> T): T =
    withTimeoutOrNull(within) { read() } ?: throw HealthReadException(TimeoutException())

/** What Health Connect refused or could not answer, as an outcome. */
internal inline fun <T> reading(read: () -> Outcome<T>): Outcome<T> =
    try {
        read()
    } catch (expected: HealthReadException) {
        Outcome.Err(AppError.Refused(HEALTH_UNREADABLE, message = null))
    }
