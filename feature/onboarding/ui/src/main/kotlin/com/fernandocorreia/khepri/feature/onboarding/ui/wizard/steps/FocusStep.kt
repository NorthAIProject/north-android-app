package com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.Haptic
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.perform
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.ui.R as OnboardingR
import com.fernandocorreia.khepri.feature.onboarding.ui.components.FieldError
import com.fernandocorreia.khepri.feature.onboarding.ui.components.icon
import com.fernandocorreia.khepri.feature.onboarding.ui.components.title
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.WizardChrome

/** iOS `FocusAreasStep`: pick any number of areas, each a check row. */
@Composable
internal fun FocusStep(
    picked: List<FocusArea>,
    error: String?,
    canContinue: Boolean,
    onToggle: (FocusArea) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    WizardChrome(
        headline = stringResource(R.string.what_should_your_coach_keep_in_view),
        subhead = stringResource(R.string.pick_any_you_can_change_these_later),
        primary = stringResource(R.string.continue_text),
        primaryEnabled = canContinue,
        onPrimary = onContinue,
        modifier = modifier,
    ) {
        Column(
            Modifier.fillMaxWidth().background(KhepriTheme.colors.surface, RoundedCornerShape(KhepriTheme.radii.medium))
        ) {
            FocusArea.entries.forEachIndexed { index, area ->
                if (index > 0) HorizontalDivider(Modifier.padding(start = 52.dp), color = KhepriTheme.colors.hairline)
                val selected = area in picked
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(value = selected, role = Role.Checkbox) {
                                view.perform(Haptic.Selection)
                                onToggle(area)
                            }
                            .padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.md)
                            .testTag("focus-${area.wire}"),
                    horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(area.icon),
                        contentDescription = null,
                        tint = KhepriTheme.colors.signal,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        stringResource(area.title),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        painterResource(
                            if (selected) OnboardingR.drawable.ic_check_circle else OnboardingR.drawable.ic_circle
                        ),
                        contentDescription = null,
                        tint = if (selected) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground,
                    )
                }
            }
        }
        FieldError(error)
    }
}
