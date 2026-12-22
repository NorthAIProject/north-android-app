package com.fernandocorreia.khepri.feature.planimport.domain.model

/**
 * A workout plan read from a file, under review. Everything the server sent goes back with it: a null field was absent
 * and stays so. Each row has an id of its own, so typing never gives it a new identity.
 */
data class WorkoutDraft(val name: String, val days: List<Day>, val unparsed: List<String>) {
    /** [weekday] is the English name the server takes, or empty until chosen. */
    data class Day(
        val label: String,
        val weekday: String,
        val exercises: List<Exercise>,
        val id: String = newRowId(),
    )

    /** [sets] and [restSeconds] are null when the file does not state them. [catalogSlug] belongs to [name] as read. */
    data class Exercise(
        val name: String,
        val reps: String,
        val load: String,
        val notes: String,
        val sets: Int? = null,
        val restSeconds: Int? = null,
        val flags: List<String>? = null,
        val catalogSlug: String? = null,
        val id: String = newRowId(),
    )

    /** Every day has its own weekday and every exercise a name: what saving needs. */
    val isReadyToSave: Boolean
        get() =
            name.isNotBlank() &&
                days.isNotEmpty() &&
                days.all { day ->
                    day.weekday.isNotEmpty() && day.exercises.isNotEmpty() && day.exercises.all { it.name.isNotBlank() }
                } &&
                repeatedWeekdays.isEmpty()

    /** Weekdays given to more than one day, which saving refuses. */
    val repeatedWeekdays: Set<String>
        get() =
            days
                .map { it.weekday }
                .filter { it.isNotEmpty() }
                .groupingBy { it }
                .eachCount()
                .filterValues { it > 1 }
                .keys

    /** Some exercise has no set count: a live workout does it as one set. */
    val hasMissingSets: Boolean
        get() = days.any { day -> day.exercises.any { it.sets == null } }

    companion object {
        /** As the server names them, Monday first. */
        val WEEKDAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    }
}
