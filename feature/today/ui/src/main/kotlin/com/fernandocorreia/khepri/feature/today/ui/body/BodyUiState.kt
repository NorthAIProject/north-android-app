package com.fernandocorreia.khepri.feature.today.ui.body

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.typedNumber
import com.fernandocorreia.khepri.feature.today.domain.model.Body
import java.time.LocalDate

/** The parts of the sheet that save. Each has one write under way at most. */
enum class BodySection {
    Soreness,
    Target,
    Pressure,
}

/** What became of the last thing saved in a section. */
sealed interface BodyNote {
    data object Sending : BodyNote

    data object Saved : BodyNote

    data class Refused(val error: AppError) : BodyNote
}

/** [body] is today's, null until it is read. */
data class BodyUiState(
    val today: LocalDate,
    val body: Body? = null,
    val region: String = BodyRegion.entries.first().key,
    /** As typed, in kg. Null until touched, when it is what the day has. */
    val target: String? = null,
    val systolic: Int = 120,
    val diastolic: Int = 80,
    val notes: Map<BodySection, BodyNote> = emptyMap(),
    val isPickingRegion: Boolean = false,
) {
    /** Nothing typed aims at nothing; a target nobody touched is left as it is. */
    val canSaveTarget: Boolean
        get() = canSave(BodySection.Target) && target != null && (target.isEmpty() || typedTarget in TargetKg)

    val typedTarget: Double?
        get() = target?.let(::typedNumber)

    val canSavePressure: Boolean
        get() = canSave(BodySection.Pressure) && diastolic < systolic

    fun canSave(section: BodySection): Boolean = notes[section] != BodyNote.Sending

    /** Something is on its way: the sheet waits for it, so that a refusal is seen. */
    val isSaving: Boolean
        get() = notes.containsValue(BodyNote.Sending)
}

private operator fun ClosedFloatingPointRange<Double>.contains(value: Double?): Boolean =
    value != null && value >= start && value <= endInclusive

private val TargetKg = 20.0..400.0
internal val SystolicMmHg = 60..260
internal val DiastolicMmHg = 30..160

sealed interface BodyEvent {
    data object OpenMeasurements : BodyEvent

    data class PickRegion(val open: Boolean) : BodyEvent

    data class Region(val key: String) : BodyEvent

    /** The region chosen is this sore: 1 stiff, 2 sore, 3 painful. */
    data class Sore(val severity: Int) : BodyEvent

    data class Clear(val region: String) : BodyEvent

    data class Target(val text: String) : BodyEvent

    data object SaveTarget : BodyEvent

    data class Systolic(val value: Int) : BodyEvent

    data class Diastolic(val value: Int) : BodyEvent

    data object SavePressure : BodyEvent

    data object Done : BodyEvent
}
