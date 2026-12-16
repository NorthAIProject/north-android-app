package com.fernandocorreia.khepri.feature.checkins.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.repository.CheckInRepository
import javax.inject.Inject

/**
 * Files today's check-in; on success every screen showing the day reloads, even when the sheet that saved it has
 * closed. Never retried.
 */
class SaveTodayCheckIn
@Inject
constructor(
    private val repository: CheckInRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(form: CheckInForm): Outcome<SavedCheckIn> = writes.run {
        repository.saveToday(form).also { if (it is Outcome.Ok) bus.changed(DataScope.Day) }
    }
}
