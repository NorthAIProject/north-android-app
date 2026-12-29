package com.fernandocorreia.khepri.feature.today.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.HealthApi
import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.api.endpoint.SorenessApi
import com.fernandocorreia.khepri.core.api.model.BloodPressureInputDto
import com.fernandocorreia.khepri.core.api.model.SorenessInputDto
import com.fernandocorreia.khepri.core.api.model.TargetWeightDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.today.domain.model.BodyEntry
import com.fernandocorreia.khepri.feature.today.domain.repository.BodyRepository
import javax.inject.Inject

/** iOS `DayActions`, the body's part. The server files each under today, a reading under now. */
internal class BodyRepositoryImpl
@Inject
constructor(private val soreness: SorenessApi, private val settings: SettingsApi, private val health: HealthApi) :
    BodyRepository {
    override suspend fun log(entry: BodyEntry): Outcome<Unit> =
        when (entry) {
            is BodyEntry.Sore ->
                apiCall(map = {}) { soreness.setSoreness(entry.region, SorenessInputDto(entry.severity)) }
            is BodyEntry.ClearSore -> apiCall(map = {}) { soreness.clearSoreness(entry.region) }
            is BodyEntry.TargetWeight -> apiCall(map = {}) { settings.setTargetWeight(TargetWeightDto(entry.kg)) }
            is BodyEntry.Pressure ->
                apiCall(map = {}) {
                    health.recordBloodPressure(BloodPressureInputDto(entry.systolic, entry.diastolic))
                }
        }
}
