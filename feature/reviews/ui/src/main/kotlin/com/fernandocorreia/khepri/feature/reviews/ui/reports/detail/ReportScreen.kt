package com.fernandocorreia.khepri.feature.reviews.ui.reports.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconToggleButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportStatus
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary
import com.fernandocorreia.khepri.feature.reviews.ui.R as ReviewsR
import com.fernandocorreia.khepri.feature.reviews.ui.reports.Standing
import com.fernandocorreia.khepri.feature.reviews.ui.reports.label
import com.fernandocorreia.khepri.feature.reviews.ui.reports.periodOf
import com.fernandocorreia.khepri.feature.reviews.ui.reports.previewReport

/** One report, to read, rate and put away. */
@Composable
fun ReportScreen(viewModel: ReportViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReportContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun ReportContent(state: ReportUiState, onEvent: (ReportEvent) -> Unit, modifier: Modifier = Modifier) {
    SectionPage(
        // The report's own title is over its text; the bar says where Back leads.
        title = stringResource(R.string.reports),
        page = state.page,
        onBack = { onEvent(ReportEvent.Back) },
        onRefresh = { onEvent(ReportEvent.Refresh) },
        tag = "report",
        modifier = modifier,
        actions = {
            if (state.canArchive) {
                IconButton(
                    onClick = { onEvent(ReportEvent.Archive) },
                    enabled = !state.archiving,
                    modifier = Modifier.testTag("report-archive"),
                ) {
                    Icon(painterResource(ReviewsR.drawable.ic_archive), stringResource(R.string.archive))
                }
            }
        },
        failedTitle = stringResource(R.string.this_report_did_not_load),
    ) { readable ->
        val summary = readable.report.summary
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
            state.error?.let { ErrorLine(it, "report-error") }
            ReportHeader(summary)
            if (summary.status == ReportStatus.Ready) ReportText(readable.text)
            else Standing(summary, state.now, Modifier.testTag("report-standing"))
            if (state.canRate) ReportRating(state.helpful) { onEvent(ReportEvent.Rate(it)) }
        }
    }
}

@Composable
private fun ReportHeader(report: ReportSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Eyebrow(stringResource(report.kind.label), color = KhepriTheme.colors.agent)
        Text(
            report.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            periodOf(report),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
        )
    }
}

@Composable
private fun ReportRating(helpful: Boolean?, onRate: (Boolean) -> Unit) {
    SurfaceCard(contentPadding = KhepriTheme.spacing.lg) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.was_this_useful),
                Modifier.weight(1f),
                KhepriTheme.colors.mutedForeground,
                style = MaterialTheme.typography.bodyMedium,
            )
            Thumb(true, helpful == true, onRate)
            Thumb(false, helpful == false, onRate)
        }
    }
}

@Composable
private fun Thumb(up: Boolean, chosen: Boolean, onRate: (Boolean) -> Unit) {
    val icon =
        when {
            up && chosen -> ReviewsR.drawable.ic_thumb_up_filled
            up -> ReviewsR.drawable.ic_thumb_up
            chosen -> ReviewsR.drawable.ic_thumb_down_filled
            else -> ReviewsR.drawable.ic_thumb_down
        }
    OutlinedIconToggleButton(
        chosen,
        { onRate(up) },
        Modifier.testTag(if (up) "report-useful" else "report-not-useful"),
        colors =
            IconButtonDefaults.outlinedIconToggleButtonColors(
                contentColor = KhepriTheme.colors.mutedForeground,
                checkedContainerColor = KhepriTheme.colors.muted,
                checkedContentColor = KhepriTheme.colors.signal,
            ),
        border = if (chosen) null else BorderStroke(1.dp, KhepriTheme.colors.input),
    ) {
        Icon(painterResource(icon), stringResource(if (up) R.string.useful else R.string.not_useful))
    }
}

@Preview
@Composable
private fun ReportPreview() {
    KhepriTheme { ReportContent(previewReport, onEvent = {}) }
}
