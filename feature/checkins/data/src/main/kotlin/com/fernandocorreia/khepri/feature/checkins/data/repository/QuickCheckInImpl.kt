package com.fernandocorreia.khepri.feature.checkins.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CheckInsApi
import com.fernandocorreia.khepri.core.api.model.CheckInRequestDto
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.QuickCheckIn
import com.fernandocorreia.khepri.core.common.QuickCheckInEnd
import com.fernandocorreia.khepri.core.common.QuickCheckInSource
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import javax.inject.Inject

/** iOS `QuickCheckInFiler`. */
internal class QuickCheckInImpl
@Inject
constructor(private val api: CheckInsApi, private val writes: AccountWrites, private val bus: DataChangeBus) :
    QuickCheckIn {
    override suspend fun file(mood: Int, energy: Int, from: QuickCheckInSource): Outcome<QuickCheckInEnd> = writes.run {
        when (val there = apiCall(map = { it }) { api.listCheckIns() }) {
            is Outcome.Err -> there
            is Outcome.Ok ->
                if (there.value.today != null) Outcome.Ok(QuickCheckInEnd(isNew = false, there.value.streak))
                else save(CheckInRequestDto(mood, energy, source = from.label))
        }
    }

    private suspend fun save(request: CheckInRequestDto): Outcome<QuickCheckInEnd> =
        apiCall(map = { QuickCheckInEnd(isNew = true, it.streak) }) { api.saveTodayCheckIn(request) }
            .also { if (it is Outcome.Ok) bus.changed(DataScope.Day) }
}
