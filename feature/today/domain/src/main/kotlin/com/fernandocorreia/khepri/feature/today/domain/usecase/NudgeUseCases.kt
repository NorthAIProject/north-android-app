package com.fernandocorreia.khepri.feature.today.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.Nudge
import com.fernandocorreia.khepri.feature.today.domain.model.Nudges
import com.fernandocorreia.khepri.feature.today.domain.repository.NudgeRepository
import javax.inject.Inject

class LoadNudges @Inject constructor(private val repository: NudgeRepository) {
    suspend operator fun invoke(): Outcome<Nudges> = repository.nudges()
}

/** The three writes tell the bell on Today to count again. */
private suspend fun <T> AccountWrites.announced(bus: DataChangeBus, write: suspend () -> Outcome<T>): Outcome<T> = run {
    write().also { if (it is Outcome.Ok) bus.changed(DataScope.Nudges) }
}

/** Follows a nudge; it counts as read even if the sheet closes first. */
class OpenNudge
@Inject
constructor(
    private val repository: NudgeRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String): Outcome<Nudge> = writes.announced(bus) { repository.open(id) }
}

class MarkNudgeRead
@Inject
constructor(
    private val repository: NudgeRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.announced(bus) { repository.read(id) }
}

class DismissNudge
@Inject
constructor(
    private val repository: NudgeRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.announced(bus) { repository.dismiss(id) }
}
