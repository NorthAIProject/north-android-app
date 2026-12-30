package com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.onboarding.ui.R as OnboardingR
import com.fernandocorreia.khepri.feature.onboarding.ui.components.Primer
import com.fernandocorreia.khepri.feature.onboarding.ui.components.PrimerList
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.WizardChrome

private val healthPrimers =
    listOf(
        Primer(
            OnboardingR.drawable.ic_focus_fitness,
            R.string.workouts_and_activity,
            R.string.steps_active_energy_and_every_workout,
        ),
        Primer(
            OnboardingR.drawable.ic_sleep,
            R.string.sleep_and_recovery,
            R.string.resting_heart_rate_and_hrv_read_only,
        ),
        Primer(OnboardingR.drawable.ic_lock, R.string.yours, R.string.choose_exactly_what_to_share_on_the_next),
    )

/**
 * iOS `HealthStep`. One Continue and no way to skip, as App Review requires of a primer (5.1.1(iv)). It opens Health
 * Connect's own screen where the phone has it, and the wizard goes on whatever is answered there.
 */
@Composable
internal fun HealthStep(working: Boolean, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    WizardChrome(
        headline = stringResource(R.string.wizard_health_title),
        subhead = stringResource(R.string.your_coach_sees_workouts_sleep_and_heart),
        primary = stringResource(R.string.continue_text),
        onPrimary = onContinue,
        working = working,
        modifier = modifier,
    ) {
        PrimerList(healthPrimers)
    }
}
