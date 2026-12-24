package com.fernandocorreia.khepri.feature.today.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.Nudge
import com.fernandocorreia.khepri.feature.today.domain.model.Nudges
import com.fernandocorreia.khepri.feature.today.domain.repository.NudgeRepository
import javax.inject.Inject

class LoadNudges @Inject constructor(private val repository: NudgeRepository) {
    suspend operator fun invoke(): Outcome<Nudges> = repository.nudges()
}

/** Follows a nudge; it counts as read even if the sheet closes first. */
class OpenNudge @Inject constructor(private val repository: NudgeRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String): Outcome<Nudge> = writes.run { repository.open(id) }
}

class MarkNudgeRead @Inject constructor(private val repository: NudgeRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run { repository.read(id) }
}

class DismissNudge @Inject constructor(private val repository: NudgeRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run { repository.dismiss(id) }
}
