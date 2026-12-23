package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.settings.data.remote.toCalendarSettings
import com.fernandocorreia.khepri.feature.settings.data.remote.toRequest
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarLink
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarSettings
import com.fernandocorreia.khepri.feature.settings.domain.repository.CalendarRepository
import javax.inject.Inject

internal class CalendarRepositoryImpl @Inject constructor(private val api: SettingsApi) : CalendarRepository {
    override suspend fun calendar(): Outcome<CalendarSettings> =
        apiCall(map = { it.toCalendarSettings() }) { api.getCalendarSettings() }

    override suspend fun connect(link: CalendarLink): Outcome<CalendarSettings> =
        apiCall(map = { it.toCalendarSettings() }) { api.connectCalendar(link.toRequest()) }

    override suspend fun disconnect(): Outcome<Unit> = apiCallUnit { api.disconnectCalendar() }
}
