package com.fernandocorreia.khepri.feature.settings.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramCode
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramSettings

interface TelegramRepository {
    suspend fun telegram(): Outcome<TelegramSettings>

    suspend fun issueCode(): Outcome<TelegramCode>

    suspend fun unlink(): Outcome<Unit>
}
