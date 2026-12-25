package com.fernandocorreia.khepri.feature.progress.ui.timeline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.groupedShape
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.feature.progress.domain.model.Timeline
import com.fernandocorreia.khepri.feature.progress.domain.model.TimelineEntry
import com.fernandocorreia.khepri.feature.progress.domain.model.TimelineFilter
import com.fernandocorreia.khepri.feature.progress.ui.components.BarMenu
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockFrame
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.RefreshError
import com.fernandocorreia.khepri.feature.progress.ui.page.PushedPage
import com.fernandocorreia.khepri.feature.progress.ui.page.ReloadOnStart
import java.time.ZoneId

@Composable
fun TimelineScreen(viewModel: TimelineViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReloadOnStart { viewModel.onEvent(TimelineEvent.Reload) }
    TimelineContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun TimelineContent(
    state: TimelineUiState,
    onEvent: (TimelineEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PushedPage(
        stringResource(R.string.timeline),
        onBack = { onEvent(TimelineEvent.Back) },
        tag = "timeline",
        modifier = modifier,
        actions = {
            if (state.filters.size > 1) KindMenu(state.filters, state.kind) { onEvent(TimelineEvent.PickKind(it)) }
        },
    ) { inner ->
        BlockFrame(
            state.timeline,
            refreshing = state.pulling,
            onRefresh = { onEvent(TimelineEvent.Refresh) },
            onRetry = { onEvent(TimelineEvent.Retry) },
            tag = "timeline",
            modifier = inner,
            failedTitle = stringResource(R.string.this_did_not_load),
        ) { timeline ->
            // Another kind starts from its top.
            key(state.kind) { Entries(timeline, state) }
        }
    }
}

@Composable
private fun KindMenu(filters: List<TimelineFilter>, chosen: String?, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    BarMenu(
        name = stringResource(R.string.show),
        options = filters.map { it.kind to stringResource(R.string.x_x_3, it.label, it.count) },
        chosen = chosen,
        open = open,
        onOpenChange = { open = it },
        onPick = {
            open = false
            onPick(it)
        },
        tag = "timeline-kind",
    )
}

@Composable
private fun Entries(timeline: Timeline, state: TimelineUiState) {
    val spacing = KhepriTheme.spacing
    LazyColumn(
        Modifier.fillMaxSize().testTag("timeline-scroll"),
        state = rememberLazyListState(),
        contentPadding = PaddingValues(start = spacing.lg, end = spacing.lg, top = spacing.sm, bottom = spacing.xxl),
    ) {
        state.timeline.refreshError?.let { error ->
            item(key = "refresh-error") { RefreshError(error, "timeline", Modifier.padding(bottom = spacing.md)) }
        }
        if (timeline.entries.isEmpty()) {
            item(key = "empty") {
                GroupedSection(Modifier.testTag("timeline-empty")) {
                    GroupedRow { BodyText(stringResource(R.string.nothing_logged_in_this_window), quiet = true) }
                }
            }
        }
        itemsIndexed(timeline.entries) { index, entry ->
            Column(Modifier.clip(groupedShape(index, timeline.entries.lastIndex))) {
                EntryRow(entry, state.zone, Modifier.testTag("timeline-entry-$index"))
                if (index < timeline.entries.lastIndex) HorizontalDivider(color = KhepriTheme.colors.hairline)
            }
        }
        if (timeline.isCut) {
            item(key = "cut") {
                QuietText(
                    stringResource(R.string.showing_the_most_recent_entries_pick_a),
                    Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm).testTag("timeline-cut"),
                )
            }
        }
    }
}

@Composable
private fun EntryRow(entry: TimelineEntry, zone: ZoneId, modifier: Modifier = Modifier) {
    GroupedRow(modifier) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Eyebrow(entry.label)
                QuietText("${abbreviatedDate(entry.at, zone)}, ${timeOfDay(entry.at, zone)}")
            }
            BodyText(entry.title)
            if (entry.detail.isNotEmpty()) QuietText(entry.detail)
        }
    }
}
