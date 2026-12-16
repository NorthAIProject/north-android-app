package com.fernandocorreia.khepri.feature.coach.domain.usecase

import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onCompletion

/** Cold. Sends a message and streams the reply; never retried. Fails with `CoachStreamException`. */
class ReplyToCoach @Inject constructor(private val repository: CoachRepository) {
    operator fun invoke(id: String, text: String, mediaId: String?): Flow<CoachEvent> =
        repository.reply(id, text, mediaId)
}

/**
 * Cold. Streams the reply owed after an approval was answered. After an Allow ([afterApproval]) the tools may have
 * changed anything until the reply ends, so every screen reloads when it ends, however it ends, as iOS `dataChanged()`.
 */
class ResumeReply @Inject constructor(private val repository: CoachRepository, private val bus: DataChangeBus) {
    operator fun invoke(id: String, afterApproval: Boolean): Flow<CoachEvent> =
        repository.resume(id).onCompletion { if (afterApproval) bus.changedEverything() }
}
