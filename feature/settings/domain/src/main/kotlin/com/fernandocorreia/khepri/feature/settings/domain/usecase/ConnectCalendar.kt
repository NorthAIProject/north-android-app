package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarLink
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarSettings
import com.fernandocorreia.khepri.feature.settings.domain.repository.CalendarRepository
import javax.inject.Inject

/** Only the Calendar page shows the calendar, so it announces nothing. */
class ConnectCalendar
@Inject
constructor(private val repository: CalendarRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(link: CalendarLink): Outcome<CalendarSettings> = writes.run {
        repository.connect(link)
    }
}
