package com.fernandocorreia.khepri.feature.checkins.domain.usecase

import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.repository.CheckInRepository
import javax.inject.Inject

/** Files today's check-in; on success every screen showing the day reloads. Never retried. */
class SaveTodayCheckIn @Inject constructor(private val repository: CheckInRepository, private val bus: DataChangeBus) {
    suspend operator fun invoke(form: CheckInForm): Outcome<SavedCheckIn> =
        repository.saveToday(form).also { if (it is Outcome.Ok) bus.changed(DataScope.Day) }
}
