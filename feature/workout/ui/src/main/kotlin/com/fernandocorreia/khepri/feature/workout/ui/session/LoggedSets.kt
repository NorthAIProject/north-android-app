package com.fernandocorreia.khepri.feature.workout.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind
import com.fernandocorreia.khepri.feature.workout.ui.components.reserveText
import com.fernandocorreia.khepri.feature.workout.ui.components.setText

/**
 * The sets of the exercise in hand done so far. Warm-ups are set apart, dimmed and lettered, since they count toward
 * neither the plan's sets nor the volume.
 */
@Composable
internal fun LoggedSets(sets: List<LoggedSet>, imperial: Boolean, modifier: Modifier = Modifier) {
    SurfaceCard(modifier.testTag("logged-sets"), contentPadding = KhepriTheme.spacing.lg) {
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            Eyebrow(stringResource(R.string.done_2))
            sets.forEach { LoggedSetRow(it, imperial) }
        }
    }
}

@Composable
private fun LoggedSetRow(set: LoggedSet, imperial: Boolean) {
    val load = setText(set.weightKg, set.reps, imperial)
    val spoken = spokenSet(set, load)
    val isWarmUp = set.kind == SetKind.WarmUp
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Badge(set)
        Text(
            load,
            style =
                (if (isWarmUp) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge).copy(
                    fontFeatureSettings = TABULAR
                ),
            fontWeight = if (isWarmUp) FontWeight.Normal else FontWeight.Medium,
            color = if (isWarmUp) KhepriTheme.colors.mutedForeground else KhepriTheme.colors.foreground,
            modifier = Modifier.weight(1f),
        )
        set.rir?.let {
            Text(
                stringResource(R.string.rir_x, reserveText(it)),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TABULAR),
                color = KhepriTheme.colors.mutedForeground,
            )
        }
    }
}

/** The number of a work set, a letter for the others. */
@Composable
private fun Badge(set: LoggedSet) {
    val isWarmUp = set.kind == SetKind.WarmUp
    val colors = KhepriTheme.colors
    Box(
        Modifier.background(if (isWarmUp) Color.Transparent else colors.train.copy(alpha = BADGE_ALPHA), CircleShape)
            .border(1.dp, if (isWarmUp) colors.mutedForeground else Color.Transparent, CircleShape)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .defaultMinSize(minWidth = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            when (set.kind) {
                SetKind.Work -> set.setNumber.toString()
                SetKind.WarmUp -> stringResource(R.string.w)
                SetKind.Drop -> stringResource(R.string.d_2)
            },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (isWarmUp) colors.mutedForeground else colors.trainText,
        )
    }
}

@Composable
private fun spokenSet(set: LoggedSet, load: String): String {
    val kind =
        when (set.kind) {
            SetKind.Work -> stringResource(R.string.set_x, set.setNumber)
            SetKind.WarmUp -> stringResource(R.string.warm_up)
            SetKind.Drop -> stringResource(R.string.drop_set)
        }
    val reserve = set.rir?.let { stringResource(R.string.x_in_reserve, reserveText(it)) }.orEmpty()
    return stringResource(R.string.x_x_7, kind, load) + reserve
}

private const val BADGE_ALPHA = 0.12f
