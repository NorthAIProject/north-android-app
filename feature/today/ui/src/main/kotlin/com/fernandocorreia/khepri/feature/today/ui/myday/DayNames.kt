package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.annotation.StringRes
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.domain.model.BmiCategory
import com.fernandocorreia.khepri.feature.today.domain.model.FastPhase

// iOS `DayMath`'s names for the server's values, as catalog strings.

/** The phase's name; null for a phase this build does not know, which then shows nothing. */
@StringRes
internal fun phaseName(phase: FastPhase): Int? =
    when (phase) {
        FastPhase.Fed -> R.string.fed
        FastPhase.Fasting -> R.string.fasting
        FastPhase.FatBurning -> R.string.fat_burning
        FastPhase.Ketosis -> R.string.ketosis
        FastPhase.Unknown -> null
    }

@StringRes
internal fun bmiName(category: BmiCategory): Int? =
    when (category) {
        BmiCategory.Underweight -> R.string.underweight
        BmiCategory.Healthy -> R.string.healthy
        BmiCategory.Overweight -> R.string.overweight
        BmiCategory.Obese -> R.string.obese
        BmiCategory.Unknown -> null
    }

/** The server's nutrient keys; a key this build does not know shows as sent. */
@StringRes internal fun nutrientName(key: String): Int? = NUTRIENT_NAMES[key]

private val NUTRIENT_NAMES =
    mapOf(
        "vitamin_a" to R.string.vitamin_a,
        "vitamin_b12" to R.string.vitamin_b12,
        "vitamin_c" to R.string.vitamin_c,
        "vitamin_d" to R.string.vitamin_d,
        "vitamin_e" to R.string.vitamin_e,
        "vitamin_k" to R.string.vitamin_k,
        "folate" to R.string.folate,
        "calcium" to R.string.calcium,
        "iron" to R.string.iron,
        "magnesium" to R.string.magnesium,
        "zinc" to R.string.zinc,
        "potassium" to R.string.potassium,
        "iodine" to R.string.iodine,
        "omega3" to R.string.omega_3,
        "fiber" to R.string.fibre,
    )
