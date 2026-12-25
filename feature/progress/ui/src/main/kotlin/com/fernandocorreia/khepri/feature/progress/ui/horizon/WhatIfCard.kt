package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.Choice
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsSection

/**
 * What would change. It moves how rested each muscle is and when progress picks up again; nothing here says that more
 * training makes anybody stronger, and the words under it say so. The last two need a plan to change.
 */
@Composable
internal fun WhatIfCard(
    whatIf: WhatIf,
    hasPlan: Boolean,
    onEvent: (HorizonEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    StatsSection(title = null, modifier = modifier.testTag("horizon-what-if")) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            CardTitle(stringResource(R.string.what_if), Modifier.weight(1f))
            if (!whatIf.isPlain) {
                TextButton(
                    onClick = { onEvent(HorizonEvent.PlainForecast) },
                    modifier = Modifier.testTag("horizon-plain"),
                ) {
                    Text(stringResource(R.string.plain_forecast))
                }
            }
        }
        QuietText(stringResource(R.string.i_take_time_off_starting_today))
        FlowRow(Modifier, Arrangement.spacedBy(KhepriTheme.spacing.sm), Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            for (weeks in 1..WhatIf.MOST_WEEKS_OFF) {
                Choice(stringResource(R.string.x_wk_off, weeks), whatIf.weeksOff == weeks, "off-$weeks") {
                    onEvent(HorizonEvent.TakeWeeksOff(weeks))
                }
            }
        }
        if (hasPlan) {
            FlowRow(
                Modifier,
                Arrangement.spacedBy(KhepriTheme.spacing.sm),
                Arrangement.spacedBy(KhepriTheme.spacing.xs),
            ) {
                Choice(stringResource(R.string.a_lighter_week_now), whatIf.lighterWeek, "lighter") {
                    onEvent(HorizonEvent.ToggleLighterWeek)
                }
                Choice(stringResource(R.string.one_more_session_a_week), whatIf.extraSession, "extra") {
                    onEvent(HorizonEvent.ToggleExtraSession)
                }
            }
        }
        QuietText(
            stringResource(
                if (whatIf.extraSession) R.string.an_extra_session_changes_how_tired_each
                else R.string.these_change_how_rested_each_muscle
            )
        )
    }
}

@Composable
private fun Choice(label: String, isOn: Boolean, tag: String, onClick: () -> Unit) {
    FilterChip(
        selected = isOn,
        onClick = onClick,
        label = { Text(label) },
        modifier = Modifier.testTag("horizon-$tag"),
        colors =
            FilterChipDefaults.filterChipColors(
                labelColor = KhepriTheme.colors.mutedForeground,
                selectedContainerColor = KhepriTheme.colors.foreground,
                selectedLabelColor = KhepriTheme.colors.background,
            ),
    )
}
