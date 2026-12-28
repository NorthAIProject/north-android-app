package com.fernandocorreia.khepri.feature.settings.ui.acknowledgements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.openOrIgnore
import com.fernandocorreia.khepri.feature.settings.ui.R as SettingsR

/** iOS `Acknowledgements`: the licences of what the app ships, the body figure's credit and its sources. */
@Composable
internal fun AcknowledgementsPage(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val links = LocalUriHandler.current
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("acknowledgements-page"),
        containerColor = KhepriTheme.colors.background,
        topBar = { SectionTopBar(stringResource(R.string.acknowledgements), onBack = onBack) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KhepriTheme.spacing.lg)
                .padding(top = KhepriTheme.spacing.sm, bottom = KhepriTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
        ) {
            GroupedSection(header = stringResource(R.string.body_figure)) {
                GroupedRow {
                    Text(
                        stringResource(R.string.body_figure_credit),
                        style = MaterialTheme.typography.bodyLarge,
                        color = KhepriTheme.colors.foreground,
                    )
                }
                SOURCES.forEachIndexed { index, (title, url) ->
                    NavigationRow(
                        label = stringResource(title),
                        onClick = { links.openOrIgnore(url) },
                        chevron = false,
                        tint = KhepriTheme.colors.signal,
                        modifier = Modifier.semantics { role = Role.Button }.testTag("acknowledgement-link-$index"),
                    )
                }
            }
            GroupedSection(header = stringResource(R.string.award_symbols)) {
                GroupedRow {
                    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
                        Text(
                            stringResource(R.string.award_symbols_credit),
                            style = MaterialTheme.typography.bodyLarge,
                            color = KhepriTheme.colors.foreground,
                        )
                        Text(
                            stringResource(SettingsR.string.lucide_licence),
                            style = MaterialTheme.typography.bodySmall,
                            color = KhepriTheme.colors.mutedForeground,
                        )
                    }
                }
            }
        }
    }
}

private val SOURCES =
    listOf(
        R.string.z_anatomy to "https://www.z-anatomy.com/",
        R.string.body_anatomy_viewer_name to "https://github.com/hpfrei/body-anatomy-3d-viewer",
        R.string.human_body_base_mesh_name to
            "https://sketchfab.com/3d-models/human-body-base-mesh-male-3678451d8ccb435e833f8a10729c09f5",
        R.string.cc_by_sa_4_name to "https://creativecommons.org/licenses/by-sa/4.0/",
    )

@Preview
@Composable
private fun AcknowledgementsPreview() {
    KhepriTheme { AcknowledgementsPage(onBack = {}) }
}
