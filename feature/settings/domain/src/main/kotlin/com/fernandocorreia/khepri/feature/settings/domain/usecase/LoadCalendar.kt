package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarSettings
import com.fernandocorreia.khepri.feature.settings.domain.repository.CalendarRepository
import javax.inject.Inject

class LoadCalendar @Inject constructor(private val repository: CalendarRepository) {
    suspend operator fun invoke(): Outcome<CalendarSettings> = repository.calendar()
}
