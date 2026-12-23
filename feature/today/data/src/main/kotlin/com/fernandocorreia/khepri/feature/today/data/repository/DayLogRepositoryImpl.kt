package com.fernandocorreia.khepri.feature.today.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CaffeineApi
import com.fernandocorreia.khepri.core.api.endpoint.CareApi
import com.fernandocorreia.khepri.core.api.endpoint.ScreenTimeApi
import com.fernandocorreia.khepri.core.api.endpoint.SupplementsApi
import com.fernandocorreia.khepri.core.api.endpoint.TrackersApi
import com.fernandocorreia.khepri.core.api.model.CaffeineInputDto
import com.fernandocorreia.khepri.core.api.model.ScreenTimeInputDto
import com.fernandocorreia.khepri.core.api.model.SupplementInputDto
import com.fernandocorreia.khepri.core.api.model.TrackerInputDto
import com.fernandocorreia.khepri.core.api.model.WaterRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry
import com.fernandocorreia.khepri.feature.today.domain.repository.DayLogRepository
import javax.inject.Inject

/** iOS `DayActions`. Without a time or a date the server files each under now, in the profile's time zone. */
internal class DayLogRepositoryImpl
@Inject
constructor(
    private val care: CareApi,
    private val caffeine: CaffeineApi,
    private val supplements: SupplementsApi,
    private val screenTime: ScreenTimeApi,
    private val trackers: TrackersApi,
) : DayLogRepository {
    override suspend fun log(entry: DayEntry): Outcome<Unit> =
        when (entry) {
            is DayEntry.Water -> apiCall(map = {}) { care.logWater(WaterRequestDto(entry.ml)) }
            is DayEntry.Caffeine -> apiCall(map = {}) { caffeine.logCaffeine(CaffeineInputDto(preset = entry.preset)) }
            is DayEntry.CaffeineAmount ->
                apiCall(map = {}) { caffeine.logCaffeine(CaffeineInputDto(mg = entry.mg, label = entry.name)) }
            is DayEntry.Supplement ->
                apiCall(map = {}) {
                    supplements.logSupplement(SupplementInputDto(preset = entry.preset, count = entry.count))
                }
            is DayEntry.ScreenTime ->
                apiCall(map = {}) {
                    screenTime.setScreenTime(
                        ScreenTimeInputDto(entry.minutes, source = ScreenTimeInputDto.Source.MANUAL)
                    )
                }
            is DayEntry.NewTracker ->
                apiCall(map = {}) { trackers.createTracker(TrackerInputDto(entry.name, lastDoneOn = entry.lastDone)) }
            is DayEntry.TrackerDone -> apiCall(map = {}) { trackers.markTrackerDone(entry.id) }
        }
}
