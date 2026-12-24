package com.fernandocorreia.khepri.feature.wellbeing.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CareApi
import com.fernandocorreia.khepri.core.api.model.CareDto
import com.fernandocorreia.khepri.core.api.model.CareFlagRequestDto
import com.fernandocorreia.khepri.core.api.model.CareReminderRequestDto
import com.fernandocorreia.khepri.core.api.model.HabitRequestDto
import com.fernandocorreia.khepri.core.api.model.WaterRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.wellbeing.data.remote.toCare
import com.fernandocorreia.khepri.feature.wellbeing.data.remote.toRequest
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.CareChange
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.CareRepository
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import retrofit2.Response

/** iOS `CareService`. */
internal class CareRepositoryImpl @Inject constructor(private val api: CareApi) : CareRepository {
    override suspend fun care(): Outcome<Care> = apiCall(map = { it.toCare() }) { api.getCare() }

    override suspend fun change(change: CareChange): Outcome<Care> = apiCall(map = { it.toCare() }) { send(change) }

    private suspend fun send(change: CareChange): Response<CareDto> =
        when (change) {
            is CareChange.AddDrink -> api.logWater(WaterRequestDto(change.ml))
            is CareChange.UndoDrink -> api.undoWater(change.id)
            is CareChange.LogNight -> api.logSleep(change.night.toRequest())
            is CareChange.AddHabit ->
                api.createHabit(HabitRequestDto(change.name, change.area.key, change.days.sorted()))
            is CareChange.MarkHabit -> api.setHabitDone(change.id, CareFlagRequestDto(change.done))
            is CareChange.DeleteHabit -> api.deleteHabit(change.id)
            is CareChange.AddReminder ->
                api.createCareReminder(
                    CareReminderRequestDto(change.label, change.time.format(CLOCK), change.days.sorted())
                )
            is CareChange.SwitchReminder -> api.setCareReminderEnabled(change.id, CareFlagRequestDto(change.on))
            is CareChange.DeleteReminder -> api.deleteCareReminder(change.id)
        }

    private companion object {
        /** The server's "HH:mm", in its digits whatever the phone's language. */
        val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    }
}
