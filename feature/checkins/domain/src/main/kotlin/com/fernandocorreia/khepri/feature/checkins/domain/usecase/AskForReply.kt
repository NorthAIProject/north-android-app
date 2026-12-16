package com.fernandocorreia.khepri.feature.checkins.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInReply
import com.fernandocorreia.khepri.feature.checkins.domain.repository.CheckInRepository
import javax.inject.Inject

/** Asks the coach for a note on today's check-in. Asked once per new check-in; never retried. */
class AskForReply @Inject constructor(private val repository: CheckInRepository) {
    suspend operator fun invoke(): Outcome<CheckInReply?> = repository.reply()
}
