package com.fernandocorreia.khepri.core.testing

import com.fernandocorreia.khepri.core.common.CaptureGateway
import com.fernandocorreia.khepri.core.model.CaptureItem
import com.fernandocorreia.khepri.core.model.CaptureOutcome
import com.fernandocorreia.khepri.core.model.CaptureReading
import com.fernandocorreia.khepri.core.model.Outcome
import kotlinx.coroutines.CompletableDeferred

public data class FakeReading(
    override val items: List<CaptureItem>,
    override val unparsed: List<String> = emptyList(),
) : CaptureReading

/** Reads back [reading] and saves all it is asked to, unless [parsed] or [committed] says otherwise. */
public class FakeCapture(public var reading: FakeReading = FakeReading(emptyList())) : CaptureGateway {
    public var parsed: Outcome<CaptureReading>? = null
    public var committed: Outcome<CaptureOutcome>? = null
    public var gate: CompletableDeferred<Unit>? = null
    public val texts: MutableList<String> = mutableListOf()

    /** The items of each commit. */
    public val commits: MutableList<List<CaptureItem>> = mutableListOf()

    override suspend fun parse(text: String): Outcome<CaptureReading> {
        texts += text
        gate?.await()
        return parsed ?: Outcome.Ok(reading)
    }

    override suspend fun commit(reading: CaptureReading, rows: List<Int>): Outcome<CaptureOutcome> {
        commits += reading.items.slice(rows)
        gate?.await()
        return committed ?: Outcome.Ok(CaptureOutcome(written = rows.size, failed = 0))
    }
}
