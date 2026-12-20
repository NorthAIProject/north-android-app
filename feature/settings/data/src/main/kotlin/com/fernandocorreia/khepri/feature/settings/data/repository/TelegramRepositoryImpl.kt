package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.settings.data.remote.toTelegramCode
import com.fernandocorreia.khepri.feature.settings.data.remote.toTelegramSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramCode
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramSettings
import com.fernandocorreia.khepri.feature.settings.domain.repository.TelegramRepository
import javax.inject.Inject

internal class TelegramRepositoryImpl @Inject constructor(private val api: SettingsApi) : TelegramRepository {
    override suspend fun telegram(): Outcome<TelegramSettings> =
        apiCall(map = { it.toTelegramSettings() }) { api.getTelegramSettings() }

    override suspend fun issueCode(): Outcome<TelegramCode> =
        apiCall(map = { it.toTelegramCode() }) { api.issueTelegramCode() }

    override suspend fun unlink(): Outcome<Unit> = apiCallUnit { api.unlinkTelegram() }
}
