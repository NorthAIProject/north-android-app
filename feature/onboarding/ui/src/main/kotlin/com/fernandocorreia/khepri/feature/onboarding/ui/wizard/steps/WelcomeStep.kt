package com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriEmblem
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.WizardChrome

/** iOS `WelcomeStep`. The emblem stands in for iOS's 3D mascot until its art is approved for this repo. */
@Composable
internal fun WelcomeStep(displayName: String?, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    WizardChrome(
        headline =
            displayName?.let { stringResource(R.string.welcome_x, it) } ?: stringResource(R.string.welcome_to_rumosol),
        subhead = stringResource(R.string.a_coach_that_remembers_across_your_goals),
        primary = stringResource(R.string.get_started),
        onPrimary = onContinue,
        modifier = modifier,
    ) {
        Box(Modifier.fillMaxWidth().padding(vertical = KhepriTheme.spacing.xxl), contentAlignment = Alignment.Center) {
            KhepriEmblem(size = 160.dp)
        }
    }
}
