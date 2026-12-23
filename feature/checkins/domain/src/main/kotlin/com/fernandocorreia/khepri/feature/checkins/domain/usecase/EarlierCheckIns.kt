package com.fernandocorreia.khepri.feature.checkins.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.repository.CheckInRepository
import javax.inject.Inject

/** Overwrites an earlier day's check-in. Never retried. */
class UpdateCheckIn
@Inject
constructor(
    private val repository: CheckInRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String, form: CheckInForm): Outcome<SavedCheckIn> = writes.run {
        repository.update(id, form).also { bus.dayChangedBy(it) }
    }
}

class DeleteCheckIn
@Inject
constructor(
    private val repository: CheckInRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run {
        repository.delete(id).also { bus.dayChangedBy(it) }
    }
}

/** A check-in that is gone was deleted somewhere else, so what is on screen is old and reloads too. */
private fun DataChangeBus.dayChangedBy(write: Outcome<*>) {
    if (write is Outcome.Ok || (write is Outcome.Err && write.error is AppError.NotFound)) changed(DataScope.Day)
}
