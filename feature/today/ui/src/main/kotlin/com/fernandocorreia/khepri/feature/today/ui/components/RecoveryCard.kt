package com.fernandocorreia.khepri.feature.today.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.Recovery
import com.fernandocorreia.khepri.core.model.RecoverySignal
import com.fernandocorreia.khepri.core.model.UsualState
import com.fernandocorreia.khepri.core.ui.InlineIcon
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.UsualText
import com.fernandocorreia.khepri.core.ui.healthIcon
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.core.ui.wholeNumber

/** iOS `RecoveryCard`: today's recovery out of 100 and the readings behind it, each against the usual. */
@Composable
internal fun RecoveryCard(recovery: Recovery, modifier: Modifier = Modifier) {
    SurfaceCard(modifier.testTag("recovery-card"), contentPadding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Eyebrow(stringResource(R.string.recovery))
            Headline(recovery)
            recovery.signals.forEach { Signal(it) }
        }
    }
}

@Composable
private fun Headline(recovery: Recovery) {
    val spoken = stringResource(R.string.recovery_x_out_of_100_x, recovery.points, recovery.label)
    FlowRow(
        Modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            wholeNumber(recovery.points.toDouble()),
            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = TABULAR),
        )
        Text(
            recovery.label,
            style = MaterialTheme.typography.titleMedium,
            color = if (recovery.isStrained) KhepriTheme.colors.warning else KhepriTheme.colors.foreground,
        )
    }
}

@Composable
private fun Signal(signal: RecoverySignal) {
    val isLarge = isLargeText()
    val row = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag("recovery-${signal.key}")
    Row(row, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        InlineIcon(healthIcon(signal.key), tint = KhepriTheme.colors.signal)
        if (isLarge) {
            Column(Modifier.weight(1f)) {
                Text(signal.label, style = MaterialTheme.typography.bodyMedium)
                Reading(signal, Alignment.Start)
            }
        } else {
            Text(signal.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Reading(signal, Alignment.End)
        }
    }
}

@Composable
private fun Reading(signal: RecoverySignal, alignment: Alignment.Horizontal) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = alignment) {
        Text(signal.latest, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR))
        UsualText(signal.usual)
    }
}

private const val TABULAR = "tnum"

@Preview
@Composable
private fun RecoveryCardPreview() {
    KhepriTheme {
        RecoveryCard(
            Recovery(
                points = 24,
                label = "Under your usual",
                isStrained = true,
                signals = listOf(RecoverySignal("hrv", "Heart rate variability", "38ms", UsualState.Below)),
            )
        )
    }
}
