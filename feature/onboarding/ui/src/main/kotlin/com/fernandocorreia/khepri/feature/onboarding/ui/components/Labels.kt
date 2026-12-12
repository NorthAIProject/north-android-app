package com.fernandocorreia.khepri.feature.onboarding.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.ui.R as OnboardingR

/** iOS `FocusArea.title`. */
@get:StringRes
internal val FocusArea.title: Int
    get() =
        when (this) {
            FocusArea.Fitness -> R.string.fitness
            FocusArea.Health -> R.string.health
            FocusArea.Work -> R.string.work
            FocusArea.Learning -> R.string.learning
            FocusArea.Personal -> R.string.personal
        }

/** iOS `FocusArea.systemImage`, as Material icons. */
@get:DrawableRes
internal val FocusArea.icon: Int
    get() =
        when (this) {
            FocusArea.Fitness -> OnboardingR.drawable.ic_focus_fitness
            FocusArea.Health -> OnboardingR.drawable.ic_focus_health
            FocusArea.Work -> OnboardingR.drawable.ic_focus_work
            FocusArea.Learning -> OnboardingR.drawable.ic_focus_learning
            FocusArea.Personal -> OnboardingR.drawable.ic_focus_personal
        }

/** iOS `FocusArea.example`: the goal idea offered for the area. */
@get:StringRes
internal val FocusArea.example: Int
    get() =
        when (this) {
            FocusArea.Fitness -> R.string.run_a_half_marathon
            FocusArea.Health -> R.string.sleep_seven_hours_on_weeknights
            FocusArea.Work -> R.string.ship_the_launch_without_burning_out
            FocusArea.Learning -> R.string.read_twelve_books_this_year
            FocusArea.Personal -> R.string.call_my_parents_every_sunday
        }

/** iOS `CoachingStyle.title`. */
@get:StringRes
internal val CoachingStyle.title: Int
    get() =
        when (this) {
            CoachingStyle.Direct -> R.string.direct
            CoachingStyle.Supportive -> R.string.supportive
            CoachingStyle.Socratic -> R.string.socratic
            CoachingStyle.Custom -> R.string.custom
        }

/** iOS `CoachingStyle.displayDetail`: the server's wording, in the app's language, for display only. */
@get:StringRes
internal val CoachingStyle.detail: Int
    get() =
        when (this) {
            CoachingStyle.Direct -> R.string.be_direct_skip_pep_talks_challenge_me
            CoachingStyle.Supportive -> R.string.be_warm_and_encouraging_celebrate
            CoachingStyle.Socratic -> R.string.ask_questions_help_me_think_it_through
            CoachingStyle.Custom -> R.string.describe_it_in_your_own_words
        }
