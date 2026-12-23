package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramCode
import com.fernandocorreia.khepri.feature.settings.domain.repository.TelegramRepository
import javax.inject.Inject

/** A one-time code for the bot. Only the Telegram page shows Telegram, so it announces nothing. */
class IssueTelegramCode
@Inject
constructor(private val repository: TelegramRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(): Outcome<TelegramCode> = writes.run {
        repository.issueCode()
    }
}
