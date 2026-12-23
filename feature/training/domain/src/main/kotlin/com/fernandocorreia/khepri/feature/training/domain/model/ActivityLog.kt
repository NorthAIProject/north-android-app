package com.fernandocorreia.khepri.feature.training.domain.model

import java.time.Instant

/** A finished activity to record. */
data class ActivityLog(val code: String, val startedAt: Instant, val minutes: Int, val distanceKm: Double? = null) {
    companion object {
        /** The code of a guided workout, which is what completes a plan day. */
        const val STRENGTH = "strength_training"
    }
}
