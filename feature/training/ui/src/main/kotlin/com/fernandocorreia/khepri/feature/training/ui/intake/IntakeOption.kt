package com.fernandocorreia.khepri.feature.training.ui.intake

import androidx.annotation.StringRes
import com.fernandocorreia.khepri.core.ui.R

/** One of the server's own words with the label it is shown by. */
internal data class IntakeOption(val value: String, @param:StringRes val label: Int)

/** The words the server's plan validator knows. */
internal val EQUIPMENT: List<IntakeOption> =
    listOf(
        IntakeOption("dumbbell", R.string.dumbbells),
        IntakeOption("barbell", R.string.barbell),
        IntakeOption("kettlebell", R.string.kettlebells),
        IntakeOption("pull-up bar", R.string.pull_up_bar),
        IntakeOption("bench", R.string.bench),
        IntakeOption("resistance band", R.string.resistance_bands),
        IntakeOption("machine", R.string.machines_cables),
        IntakeOption("treadmill", R.string.treadmill),
        IntakeOption("bike", R.string.bike),
        IntakeOption("rower", R.string.rower),
    )

internal val EXPERIENCE: List<IntakeOption> =
    listOf(
        IntakeOption("beginner", R.string.new_to_training),
        IntakeOption("returning", R.string.coming_back_after_a_break),
        IntakeOption("intermediate", R.string.training_regularly),
        IntakeOption("advanced", R.string.years_of_consistent_training),
    )
