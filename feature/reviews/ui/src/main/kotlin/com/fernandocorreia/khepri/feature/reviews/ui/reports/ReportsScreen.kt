package com.fernandocorreia.khepri.feature.reviews.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.PageFrame
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.StalenessLine
import com.fernandocorreia.khepri.core.ui.groupedShape
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary
import com.fernandocorreia.khepri.feature.reviews.ui.R as ReviewsR

/** The coach's written reviews, newest first. */
@Composable
fun ReportsScreen(viewModel: ReportsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReportsContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun ReportsContent(state: ReportsUiState, onEvent: (ReportsEvent) -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier.testTag("reports"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = {
            SectionTopBar(
                stringResource(R.string.reports),
                { onEvent(ReportsEvent.Back) },
                actions = { ArchivedToggle(state.archived) { onEvent(ReportsEvent.ShowArchived(it)) } },
            )
        },
    ) { padding ->
        PageFrame(state.page, { onEvent(ReportsEvent.Refresh) }, "reports", Modifier.padding(padding)) { reports ->
            if (reports.isEmpty()) NoReports() else ReportList(reports, state, onEvent)
        }
    }
}

@Composable
private fun ArchivedToggle(archived: Boolean, onChange: (Boolean) -> Unit) {
    IconToggleButton(
        archived,
        onChange,
        Modifier.testTag("reports-show-archived"),
        colors =
            IconButtonDefaults.iconToggleButtonColors(
                checkedContentColor = KhepriTheme.colors.signal,
                checkedContainerColor = KhepriTheme.colors.muted,
            ),
    ) {
        Icon(painterResource(ReviewsR.drawable.ic_archive), stringResource(R.string.show_archived))
    }
}

@Composable
private fun ReportList(reports: List<ReportSummary>, state: ReportsUiState, onEvent: (ReportsEvent) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().testTag("reports-list"),
        contentPadding =
            PaddingValues(
                start = KhepriTheme.spacing.lg,
                top = KhepriTheme.spacing.sm,
                end = KhepriTheme.spacing.lg,
                bottom = KhepriTheme.spacing.xxl,
            ),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        state.page.stale?.let { item(key = "stale") { StalenessLine(it) } }
        itemsIndexed(reports, key = { _, report -> report.id }) { index, report ->
            ReportRow(
                report,
                state.now,
                onOpen = { onEvent(ReportsEvent.Open(report.id)) },
                modifier = Modifier.animateItem().clip(groupedShape(index, reports.lastIndex)),
            )
        }
    }
}

/** Scrolls, so an empty page can still be pulled to refresh. */
@Composable
private fun NoReports() {
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(KhepriTheme.spacing.xxl)
            .testTag("reports-empty"),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(ReviewsR.drawable.ic_reports),
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = KhepriTheme.colors.mutedForeground,
        )
        Text(
            stringResource(R.string.no_reports_yet),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.your_coach_writes_one_at_the_end_of_each),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview
@Composable
private fun ReportsPreview() {
    KhepriTheme { ReportsContent(previewReports, onEvent = {}) }
}
