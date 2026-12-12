package com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.onboarding.ui.R as OnboardingR
import com.fernandocorreia.khepri.feature.onboarding.ui.components.Primer
import com.fernandocorreia.khepri.feature.onboarding.ui.components.PrimerList
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.WizardChrome

private val notificationPrimers =
    listOf(
        Primer(
            OnboardingR.drawable.ic_strength,
            R.string.before_a_workout,
            R.string.at_the_time_you_plan_it_with_a_button_to,
        ),
        Primer(
            OnboardingR.drawable.ic_water,
            R.string.care_reminders,
            R.string.water_meals_and_habits_at_the_times_you,
        ),
    )

/**
 * iOS `NotificationsStep`: one Continue that leads to the system's question, never past it; [working] while it is open.
 */
@Composable
internal fun NotificationsStep(working: Boolean, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    WizardChrome(
        headline = stringResource(R.string.a_nudge_before_it_matters),
        subhead = stringResource(R.string.only_the_reminders_you_set_up_nothing),
        primary = stringResource(R.string.continue_text),
        onPrimary = onContinue,
        working = working,
        modifier = modifier,
    ) {
        PrimerList(notificationPrimers)
    }
}

/**
 * Asks for `POST_NOTIFICATIONS` and calls [onAnswer] once the person has answered, whatever the answer. Below API 33,
 * or with the permission already granted, there is nothing to ask and it answers at once.
 */
@Composable
internal fun rememberNotificationAsk(onAnswer: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val answered by rememberUpdatedState(onAnswer)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { answered() }
    return remember(context, launcher) {
        {
            val granted =
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                        PackageManager.PERMISSION_GRANTED
            if (granted) answered() else launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
