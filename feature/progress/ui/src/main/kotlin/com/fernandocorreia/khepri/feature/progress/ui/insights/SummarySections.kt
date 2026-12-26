package com.fernandocorreia.khepri.feature.progress.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.Sparkline
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.progress.domain.model.HealthMetric
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsSummary
import com.fernandocorreia.khepri.feature.progress.domain.model.PinnedNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.Recovery
import com.fernandocorreia.khepri.feature.progress.domain.model.RecoverySignal
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockContent
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.ChangeText
import com.fernandocorreia.khepri.feature.progress.ui.components.InlineIcon
import com.fernandocorreia.khepri.feature.progress.ui.components.LinkRow
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.TABULAR
import com.fernandocorreia.khepri.feature.progress.ui.components.UsualText
import com.fernandocorreia.khepri.feature.progress.ui.components.healthIcon

/** How many areas are on track, or that nothing is logged; nothing when no area could be judged. */
@Composable
internal fun OnTrack(summary: InsightsSummary) {
    when {
        summary.isEmpty -> BodyText(stringResource(R.string.nothing_logged_in_window), quiet = true)
        summary.judged > 0 ->
            Text(
                stringResource(R.string.x_of_x_on_track, summary.onTrack, summary.judged),
                Modifier.testTag("insights-on-track"),
                style = MaterialTheme.typography.headlineMedium,
            )
    }
}

/** Today's recovery and the readings behind it, each opening its metric. */
@Composable
internal fun RecoverySection(recovery: Recovery, openMetric: (String) -> Unit) {
    GroupedSection(
        Modifier.testTag("insights-recovery"),
        header = stringResource(R.string.recovery_today),
        footer = stringResource(R.string.hrv_resting_heart_rate_and_last_nights),
    ) {
        val spoken = stringResource(R.string.recovery_x_out_of_100_x, recovery.points, recovery.label)
        GroupedRow {
            FlowRow(
                Modifier.clearAndSetSemantics { contentDescription = spoken },
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    recovery.points.toString(),
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = TABULAR),
                )
                Text(
                    recovery.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (recovery.isStrained) KhepriTheme.colors.signal else KhepriTheme.colors.foreground,
                )
            }
        }
        recovery.signals.forEach { signal ->
            LinkRow({ openMetric(signal.key) }, Modifier.testTag("insights-signal-${signal.key}")) {
                InlineIcon(healthIcon(signal.key), tint = KhepriTheme.colors.signal)
                Signal(signal)
            }
        }
    }
}

@Composable
private fun RowScope.Signal(signal: RecoverySignal) {
    val value = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR)
    if (isLargeText()) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            BodyText(signal.label)
            Text(signal.latest, style = value)
            UsualText(signal.usual)
        }
    } else {
        BodyText(signal.label, Modifier.weight(1f))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.End) {
            Text(signal.latest, style = value)
            UsualText(signal.usual)
        }
    }
}

/** The few numbers worth watching, each opening its metric when it has one. */
@Composable
internal fun PinnedSection(pinned: List<PinnedNumber>, openMetric: (String) -> Unit) {
    if (pinned.isEmpty()) return
    GroupedSection(header = stringResource(R.string.worth_watching)) {
        pinned.forEachIndexed { index, number ->
            val key = number.metricKey
            LinkRow(key?.let { { openMetric(it) } }, Modifier.testTag("insights-pinned-${key ?: index}")) {
                Pinned(number)
            }
        }
    }
}

@Composable
private fun RowScope.Pinned(number: PinnedNumber) {
    Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        Eyebrow(number.label)
        Text(
            number.value,
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = TABULAR),
            color = KhepriTheme.colors.foreground,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            number.change?.let { ChangeText(it) }
            if (number.note.isNotEmpty()) QuietText(number.note)
        }
        if (isLargeText()) RecentLine(number.recent)
    }
    if (!isLargeText()) RecentLine(number.recent)
}

/** The metrics the phone's health data feeds; the section stands on its own whatever the summary did. */
@Composable
internal fun HealthSection(health: StatsBlock<List<HealthMetric>>, onRetry: () -> Unit, openMetric: (String) -> Unit) {
    GroupedSection(
        Modifier.testTag("insights-health"),
        header = stringResource(R.string.health),
        footer = stringResource(R.string.from_health_connect_against_your_usual),
    ) {
        val metrics = health.value.orEmpty()
        if (metrics.isEmpty()) {
            GroupedRow {
                Column(Modifier.weight(1f)) {
                    BlockContent(health, "insights-health", onRetry) {
                        BodyText(stringResource(R.string.nothing_from_health_connect_lately), quiet = true)
                    }
                }
            }
        }
        metrics.forEach { metric ->
            LinkRow({ openMetric(metric.key) }, Modifier.testTag("insights-health-${metric.key}")) { Health(metric) }
        }
    }
}

@Composable
private fun RowScope.Health(metric: HealthMetric) {
    Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            InlineIcon(healthIcon(metric.key), tint = KhepriTheme.colors.signal)
            BodyText(metric.label)
        }
        Text(
            metric.latest,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = TABULAR),
            color = KhepriTheme.colors.foreground,
        )
        UsualText(metric.usual)
        if (isLargeText()) RecentLine(metric.recent)
    }
    if (!isLargeText()) RecentLine(metric.recent)
}

/** The shape of the last days; one alone has none. */
@Composable
private fun RecentLine(recent: List<Double>) {
    if (recent.size > 1) Sparkline(recent, Modifier.size(width = 88.dp, height = 36.dp))
}

/** What the server found worth saying, in its words. */
@Composable
internal fun Highlights(highlights: List<String>) {
    if (highlights.isEmpty()) return
    GroupedSection(header = stringResource(R.string.highlights)) {
        highlights.forEach { GroupedRow { BodyText(it) } }
    }
}
