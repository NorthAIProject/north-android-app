package com.fernandocorreia.khepri.feature.checkins.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CaptureApi
import com.fernandocorreia.khepri.core.api.model.CaptureItemDto
import com.fernandocorreia.khepri.core.api.model.CommitRequestDto
import com.fernandocorreia.khepri.core.api.model.CommitResponseDto
import com.fernandocorreia.khepri.core.api.model.ParseRequestDto
import com.fernandocorreia.khepri.core.api.model.ParseResponseDto
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.CaptureGateway
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.CaptureItem
import com.fernandocorreia.khepri.core.model.CaptureOutcome
import com.fernandocorreia.khepri.core.model.CaptureReading
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import javax.inject.Inject

/** iOS `CaptureService`. An item goes back to the server with every field of the contract it came with. */
internal class CaptureGatewayImpl
@Inject
constructor(private val api: CaptureApi, private val writes: AccountWrites, private val bus: DataChangeBus) :
    CaptureGateway {
    override suspend fun parse(text: String): Outcome<CaptureReading> =
        apiCall(map = { it.toReading() }) { api.parseCapture(ParseRequestDto(text)) }

    /** A sentence can hold food, a weight, a drink or a check-in, so both the day and nutrition changed. */
    override suspend fun commit(reading: CaptureReading, rows: List<Int>): Outcome<CaptureOutcome> = writes.run {
        val sent = CommitRequestDto((reading as Reading).sent.slice(rows))
        apiCall(map = { it.toOutcome() }) { api.commitCapture(sent) }
            .also { answer ->
                if (answer is Outcome.Ok && answer.value.written > 0) {
                    bus.changed(DataScope.Day)
                    bus.changed(DataScope.Nutrition)
                }
            }
    }

    /** [sent] are the server's own items, in the order of [items]. */
    private class Reading(val sent: List<CaptureItemDto>, override val unparsed: List<String>) : CaptureReading {
        override val items = sent.map { CaptureItem(it.kind.value, it.source, it.uncertain == true, it.problem) }
    }

    /**
     * An item of a kind added after this build cannot be sent back, as its kind is not kept, so it is one of the parts
     * that were not understood.
     */
    private fun ParseResponseDto.toReading(): CaptureReading {
        val (known, unknown) = items.partition { it.kind != CaptureItemDto.Kind.UNKNOWN }
        return Reading(known, unparsed + unknown.map { it.source })
    }

    /** One the server passed over was not saved either. */
    private fun CommitResponseDto.toOutcome() = CaptureOutcome(written, failed + skipped.orEmpty().size)
}
