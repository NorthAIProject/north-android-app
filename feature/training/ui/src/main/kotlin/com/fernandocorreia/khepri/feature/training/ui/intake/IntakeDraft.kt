package com.fernandocorreia.khepri.feature.training.ui.intake

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake

/** The answers of the form, each kept on its own: the last plan's fill in only those not [touched] yet. */
internal enum class IntakeField {
    Goal,
    Experience,
    Days,
    Minutes,
    Equipment,
    Weekdays,
    Limitations,
}

/** The form across process death. */
internal class IntakeDraft(private val saved: SavedStateHandle) {
    val touched: Set<IntakeField>
        get() = saved.get<ArrayList<String>>(TOUCHED).orEmpty().mapTo(mutableSetOf(), IntakeField::valueOf)

    /** Whether the last plan's answers were looked up already, for this form. */
    var isPrefilled: Boolean
        get() = saved[PREFILLED] ?: false
        set(value) {
            saved[PREFILLED] = value
        }

    fun touch(field: IntakeField) {
        saved[TOUCHED] = ArrayList((touched + field).map { it.name })
    }

    fun read(empty: TrainingIntake): TrainingIntake =
        TrainingIntake(
            goal = saved[IntakeField.Goal.name] ?: empty.goal,
            experience = saved[IntakeField.Experience.name] ?: empty.experience,
            daysPerWeek = saved[IntakeField.Days.name] ?: empty.daysPerWeek,
            sessionMinutes = saved[IntakeField.Minutes.name] ?: empty.sessionMinutes,
            equipment = saved.get<ArrayList<String>>(IntakeField.Equipment.name)?.toSet() ?: empty.equipment,
            limitations = saved[IntakeField.Limitations.name] ?: empty.limitations,
            weekdays = saved.get<ArrayList<String>>(IntakeField.Weekdays.name)?.toSet() ?: empty.weekdays,
        )

    fun write(form: TrainingIntake) {
        saved[IntakeField.Goal.name] = form.goal
        saved[IntakeField.Experience.name] = form.experience
        saved[IntakeField.Days.name] = form.daysPerWeek
        saved[IntakeField.Minutes.name] = form.sessionMinutes
        saved[IntakeField.Equipment.name] = ArrayList(form.equipment)
        saved[IntakeField.Limitations.name] = form.limitations
        saved[IntakeField.Weekdays.name] = ArrayList(form.weekdays)
    }

    private companion object {
        const val TOUCHED = "touched"
        const val PREFILLED = "prefilled"
    }
}

/** [last]'s answers, but for the [kept] ones. */
internal fun TrainingIntake.filledFrom(last: TrainingIntake, kept: Set<IntakeField>): TrainingIntake {
    fun <T> pick(field: IntakeField, value: (TrainingIntake) -> T): T = value(if (field in kept) this else last)
    return TrainingIntake(
        goal = pick(IntakeField.Goal) { it.goal },
        experience = pick(IntakeField.Experience) { it.experience },
        daysPerWeek = pick(IntakeField.Days) { it.daysPerWeek },
        sessionMinutes = pick(IntakeField.Minutes) { it.sessionMinutes },
        equipment = pick(IntakeField.Equipment) { it.equipment },
        limitations = pick(IntakeField.Limitations) { it.limitations },
        weekdays = pick(IntakeField.Weekdays) { it.weekdays },
    )
}
