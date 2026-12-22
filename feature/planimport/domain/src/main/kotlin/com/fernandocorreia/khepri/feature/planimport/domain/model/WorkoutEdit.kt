package com.fernandocorreia.khepri.feature.planimport.domain.model

/** A change the person makes to a [WorkoutDraft]. */
sealed interface WorkoutEdit {
    data class Name(val text: String) : WorkoutEdit

    data class Weekday(val dayId: String, val weekday: String) : WorkoutEdit

    data class RemoveDay(val dayId: String) : WorkoutEdit

    data class RemoveExercise(val exerciseId: String) : WorkoutEdit

    /** [text] as typed into [field] of an exercise. */
    data class Exercise(val exerciseId: String, val field: ExerciseField, val text: String) : WorkoutEdit
}

enum class ExerciseField {
    Name,
    Sets,
    Reps,
    Load,
    Rest,
    Notes,
}

fun WorkoutDraft.edited(edit: WorkoutEdit): WorkoutDraft =
    when (edit) {
        is WorkoutEdit.Name -> copy(name = edit.text)
        is WorkoutEdit.Weekday ->
            copy(days = days.map { if (it.id == edit.dayId) it.copy(weekday = edit.weekday) else it })
        is WorkoutEdit.RemoveDay -> copy(days = days.filterNot { it.id == edit.dayId })
        is WorkoutEdit.RemoveExercise ->
            copy(days = days.map { day -> day.copy(exercises = day.exercises.filterNot { it.id == edit.exerciseId }) })
        is WorkoutEdit.Exercise ->
            copy(
                days =
                    days.map { day ->
                        day.copy(
                            exercises =
                                day.exercises.map {
                                    if (it.id == edit.exerciseId) it.edited(edit.field, edit.text) else it
                                }
                        )
                    }
            )
    }

private fun WorkoutDraft.Exercise.edited(field: ExerciseField, text: String): WorkoutDraft.Exercise =
    when (field) {
        // The catalog match belongs to the name as it was read. Under a new name the server matches again on save.
        ExerciseField.Name -> if (text == name) this else copy(name = text, catalogSlug = null)
        ExerciseField.Sets -> copy(sets = count(text))
        ExerciseField.Reps -> copy(reps = text)
        ExerciseField.Load -> copy(load = text)
        ExerciseField.Rest -> copy(restSeconds = count(text))
        ExerciseField.Notes -> copy(notes = text)
    }

/** Typed digits; empty is "not stated", never zero. */
private fun count(text: String): Int? = text.filter { it.isDigit() }.toIntOrNull()
