package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.repository.TelegramRepository
import javax.inject.Inject

/** Only the Telegram page shows Telegram, so it announces nothing. */
class UnlinkTelegram
@Inject
constructor(private val repository: TelegramRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(): Outcome<Unit> = writes.run {
        repository.unlink()
    }
}
