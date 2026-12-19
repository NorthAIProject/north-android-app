package com.fernandocorreia.khepri.feature.settings.ui.units

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.UnitsSystem
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage

@Composable
internal fun UnitsPage(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: UnitsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    UnitsContent(state, viewModel::onEvent, onBack, modifier)
}

/** Metric or Imperial as one segmented control (iOS `.segmented`). Units this build does not know show neither. */
@Composable
internal fun UnitsContent(
    state: Editable<Preferences>,
    onEvent: (UnitsEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditablePage(
        title = stringResource(R.string.units),
        editable = state,
        onBack = onBack,
        onRetry = { onEvent(UnitsEvent.Retry) },
        tag = "units-page",
        modifier = modifier,
    ) { preferences ->
        val colors = KhepriTheme.colors
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            CHOICES.forEachIndexed { index, (units, label) ->
                SegmentedButton(
                    selected = preferences.units == units,
                    onClick = { onEvent(UnitsEvent.Pick(units)) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = CHOICES.size),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("units-${units.name.lowercase()}"),
                    colors =
                        SegmentedButtonDefaults.colors(
                            activeContainerColor = colors.signal,
                            activeContentColor = colors.primaryForeground,
                            activeBorderColor = colors.signal,
                            inactiveContainerColor = colors.card,
                            inactiveContentColor = colors.cardForeground,
                            inactiveBorderColor = colors.border,
                        ),
                    icon = {},
                ) {
                    ShrinkingText(stringResource(label), style = MaterialTheme.typography.labelLarge, fontWeight = null)
                }
            }
        }
    }
}

private val CHOICES = listOf(UnitsSystem.Metric to R.string.metric, UnitsSystem.Imperial to R.string.imperial)

@Preview
@Composable
private fun UnitsPreview() {
    val preferences = Preferences(UnitsSystem.Metric, defaultGoal = "maintain", defaultMacroSplit = "balanced")
    KhepriTheme { UnitsContent(Editable(preferences, preferences), onEvent = {}, onBack = {}) }
}
