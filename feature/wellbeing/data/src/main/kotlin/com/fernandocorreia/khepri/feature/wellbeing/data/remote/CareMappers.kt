package com.fernandocorreia.khepri.feature.wellbeing.data.remote

import com.fernandocorreia.khepri.core.api.model.CareDto
import com.fernandocorreia.khepri.core.api.model.CareLastNightDto
import com.fernandocorreia.khepri.core.api.model.CarePointDto
import com.fernandocorreia.khepri.core.api.model.CareWaterDto
import com.fernandocorreia.khepri.core.api.model.SleepRequestDto
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DayAmount
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Drink
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Habit
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Night
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Reminder
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Water

internal fun CareDto.toCare(): Care =
    Care(
        water = water.toWater(),
        lastNight = lastNight?.toNight(),
        habits = habits.map { Habit(it.id, it.name, it.streak, it.doneToday, it.scheduledToday) },
        reminders = reminders.map { Reminder(it.id, it.label, it.timeOfDay, it.enabled, it.due) },
        waterWeek = waterWeek.map { it.toAmount() },
        sleepWeek = sleepWeek.map { it.toAmount() },
    )

private fun CareWaterDto.toWater() =
    Water(totalMl, targetMl, propertyEntries.map { Drink(it.id, it.amountMl, it.loggedAt) })

private fun CareLastNightDto.toNight() =
    Night(
        minutes = durationMinutes,
        quality = quality,
        bedtime = bedtime?.ifBlank { null },
        wakeTime = wakeTime?.ifBlank { null },
        notes = notes?.ifBlank { null },
    )

private fun CarePointDto.toAmount() = DayAmount(label, value)

internal fun Night.toRequest(): SleepRequestDto = SleepRequestDto(minutes, quality, bedtime, wakeTime, notes)
