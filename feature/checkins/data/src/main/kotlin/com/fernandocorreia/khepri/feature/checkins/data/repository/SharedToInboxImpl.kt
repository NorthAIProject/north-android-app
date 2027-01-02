package com.fernandocorreia.khepri.feature.checkins.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.InboxApi
import com.fernandocorreia.khepri.core.api.model.AddToInboxRequestDto
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.SharedToInbox
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import javax.inject.Inject

internal class SharedToInboxImpl @Inject constructor(private val api: InboxApi, private val writes: AccountWrites) :
    SharedToInbox {
    override suspend fun add(text: String): Outcome<Unit> = writes.run {
        apiCall(map = {}) { api.addToInbox(AddToInboxRequestDto(text, AddToInboxRequestDto.Source.SHARE)) }
    }
}
