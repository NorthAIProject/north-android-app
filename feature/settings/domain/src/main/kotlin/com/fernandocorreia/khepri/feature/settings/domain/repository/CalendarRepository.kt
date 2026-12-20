package com.fernandocorreia.khepri.feature.settings.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarLink
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarSettings

interface CalendarRepository {
    suspend fun calendar(): Outcome<CalendarSettings>

    suspend fun connect(link: CalendarLink): Outcome<CalendarSettings>

    suspend fun disconnect(): Outcome<Unit>
}
