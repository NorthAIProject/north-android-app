package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/**
 * iOS `WizardChrome`: every step's layout. A headline, an optional supporting line and the step's content scroll; the
 * call to action stays pinned below them, above the keyboard, on a bar that runs to the screen's edges. The headline is
 * the step's pane title, so TalkBack says which step it is when the step changes.
 */
@Composable
internal fun WizardChrome(
    headline: String,
    primary: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    subhead: String? = null,
    primaryEnabled: Boolean = true,
    working: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().semantics { paneTitle = headline }) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.widthIn(max = WIZARD_MAX_WIDTH.dp)
                    .fillMaxWidth()
                    .padding(horizontal = KhepriTheme.spacing.xl, vertical = KhepriTheme.spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
            ) {
                Text(
                    headline,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() },
                )
                subhead?.let {
                    Text(it, style = MaterialTheme.typography.bodyLarge, color = KhepriTheme.colors.mutedForeground)
                }
                Spacer(Modifier.height(KhepriTheme.spacing.md))
                content()
            }
        }
        Box(
            Modifier.fillMaxWidth()
                .background(KhepriTheme.colors.surface)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
            contentAlignment = Alignment.Center,
        ) {
            ProminentButton(
                text = primary,
                onClick = onPrimary,
                enabled = primaryEnabled,
                loading = working,
                modifier =
                    Modifier.widthIn(max = WIZARD_MAX_WIDTH.dp)
                        .padding(horizontal = KhepriTheme.spacing.xl, vertical = KhepriTheme.spacing.md)
                        .testTag("wizard-continue"),
            )
        }
    }
}
