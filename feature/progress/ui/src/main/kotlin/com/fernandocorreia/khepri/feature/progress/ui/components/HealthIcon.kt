package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.annotation.DrawableRes
import com.fernandocorreia.khepri.feature.progress.ui.R

/** iOS `HealthSymbol`: a mark for each metric this build knows. One added on the server later gets the heart. */
@DrawableRes
internal fun healthIcon(key: String): Int =
    when (key) {
        "steps" -> R.drawable.ic_steps
        "active-energy" -> R.drawable.ic_energy
        "exercise-minutes" -> R.drawable.ic_exercise
        "stand-hours" -> R.drawable.ic_stand
        "daylight" -> R.drawable.ic_daylight
        "resting-heart-rate" -> R.drawable.ic_heart
        "hrv" -> R.drawable.ic_hrv
        "vo2max" -> R.drawable.ic_lungs
        "weight" -> R.drawable.ic_weight
        "sleep" -> R.drawable.ic_sleep
        else -> R.drawable.ic_health
    }
