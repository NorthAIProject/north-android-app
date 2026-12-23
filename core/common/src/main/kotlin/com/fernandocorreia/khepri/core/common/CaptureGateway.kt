package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.CaptureOutcome
import com.fernandocorreia.khepri.core.model.CaptureReading
import com.fernandocorreia.khepri.core.model.Outcome

/**
 * "Drank 500 ml and slept 7 hours", in two steps: the sentence is read, then what the person confirmed is saved. For
 * every feature that takes a sentence; the check-ins feature's data talks to the server.
 */
public interface CaptureGateway {
    /** Reads [text]. Nothing is saved. */
    public suspend fun parse(text: String): Outcome<CaptureReading>

    /**
     * Saves the items at [rows] of [reading], which this gateway answered with. It finishes also when the caller goes
     * away, and says what it changed. Never retried.
     */
    public suspend fun commit(reading: CaptureReading, rows: List<Int>): Outcome<CaptureOutcome>
}
