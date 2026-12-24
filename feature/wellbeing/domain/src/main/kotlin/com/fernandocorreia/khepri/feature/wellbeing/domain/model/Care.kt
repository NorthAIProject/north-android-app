package com.fernandocorreia.khepri.feature.wellbeing.domain.model

import java.time.Instant
import java.time.LocalTime

/** Today's care, always as the server sent it: totals and streaks are never added up here. */
data class Care(
    val water: Water,
    val lastNight: Night?,
    val habits: List<Habit>,
    val reminders: List<Reminder>,
    val waterWeek: List<DayAmount>,
    val sleepWeek: List<DayAmount>,
) {
    /** Whether either week has anything to draw. */
    val hasWeek: Boolean
        get() = (waterWeek + sleepWeek).any { it.value > 0 }
}

data class Water(val totalMl: Int, val targetMl: Int, val drinks: List<Drink>)

data class Drink(val id: String, val ml: Int, val at: Instant)

/**
 * A night's sleep. [bedtime] and [wakeTime] are as the server keeps them, "HH:mm" or anything else: they are shown and
 * sent back, never reckoned with.
 */
data class Night(
    val minutes: Int,
    val quality: Int? = null,
    val bedtime: String? = null,
    val wakeTime: String? = null,
    val notes: String? = null,
)

data class Habit(
    val id: String,
    val name: String,
    val streak: Int,
    val doneToday: Boolean,
    val scheduledToday: Boolean,
)

/** [time] is as the server keeps it, "HH:mm". */
data class Reminder(val id: String, val label: String, val time: String, val enabled: Boolean, val due: Boolean)

/** One bar of a week. [label] is the server's short name for the day. */
data class DayAmount(val label: String, val value: Double)

/** One thing changed on the Care page. Days are 0 (Sunday) to 6. */
sealed interface CareChange {
    data class AddDrink(val ml: Int) : CareChange

    data class UndoDrink(val id: String) : CareChange

    /** Replaces the whole night: what is left out is gone. */
    data class LogNight(val night: Night) : CareChange

    data class AddHabit(val name: String, val area: HabitArea, val days: Set<Int>) : CareChange

    data class MarkHabit(val id: String, val done: Boolean) : CareChange

    data class DeleteHabit(val id: String) : CareChange

    data class AddReminder(val label: String, val time: LocalTime, val days: Set<Int>) : CareChange

    data class SwitchReminder(val id: String, val on: Boolean) : CareChange

    data class DeleteReminder(val id: String) : CareChange
}

/** The part of life a habit belongs to, by the server's [key]. */
enum class HabitArea(val key: String) {
    Fitness("fitness"),
    Health("health"),
    Work("work"),
    Learning("learning"),
    Personal("personal"),
    Other("other"),
}
