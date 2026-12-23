package com.fernandocorreia.khepri.feature.today.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry
import com.fernandocorreia.khepri.feature.today.domain.repository.DayLogRepository
import javax.inject.Inject

/** Adds one thing to today; on success the day screens reload, also when the sheet it came from is gone. */
class LogToDay
@Inject
constructor(
    private val repository: DayLogRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(entry: DayEntry): Outcome<Unit> = writes.run {
        repository.log(entry).also { if (it is Outcome.Ok) bus.changed(DataScope.Day) }
    }
}
