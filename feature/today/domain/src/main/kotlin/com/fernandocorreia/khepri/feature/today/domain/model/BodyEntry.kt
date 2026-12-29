package com.fernandocorreia.khepri.feature.today.domain.model

/** One thing the body sheet saves. All of it is for the server's today, whatever day is on screen. */
sealed interface BodyEntry {
    /** [severity] is 1 stiff, 2 sore, 3 painful. */
    data class Sore(val region: String, val severity: Int) : BodyEntry

    data class ClearSore(val region: String) : BodyEntry

    /** Null aims at nothing. */
    data class TargetWeight(val kg: Double?) : BodyEntry

    data class Pressure(val systolic: Int, val diastolic: Int) : BodyEntry
}
