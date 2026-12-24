package com.fernandocorreia.khepri.feature.wellbeing.ui.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Journal
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.JournalEntry
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.MoodTrend
import java.time.Instant
import java.time.ZoneId

@Composable
fun JournalScreen(viewModel: JournalViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    JournalContent(state, viewModel::onEvent, modifier)
}

@Composable
fun JournalContent(state: JournalUiState, onEvent: (JournalEvent) -> Unit, modifier: Modifier = Modifier) {
    SectionPage(
        title = stringResource(R.string.journal),
        page = state.page,
        onBack = { onEvent(JournalEvent.Back) },
        onRefresh = { onEvent(JournalEvent.Refresh) },
        tag = "journal",
        modifier = modifier,
        actions = {
            IconButton(onClick = { onEvent(JournalEvent.Write) }, modifier = Modifier.testTag("journal-write")) {
                Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.write))
            }
        },
    ) { journal ->
        if (journal.trend.checkIns > 0) Trend(journal.trend)
        if (journal.entries.isEmpty()) {
            Text(
                stringResource(R.string.nothing_written_yet),
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg).testTag("journal-empty"),
            )
        } else {
            GroupedSection { journal.entries.forEach { entry -> key(entry.id) { EntryRow(entry, state.zone) } } }
        }
    }
}

@Composable
private fun Trend(trend: MoodTrend) {
    GroupedSection(
        Modifier.testTag("journal-trend"),
        footer = stringResource(R.string.average_of_your_last_x_check_ins_out_of, trend.checkIns),
    ) {
        ControlRow {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
            ) {
                Average(trend.mood, stringResource(R.string.mood_2))
                Average(trend.energy, stringResource(R.string.energy_2))
            }
        }
    }
}

@Composable
private fun Average(value: Double, label: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            oneDecimal(value),
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Light,
        )
        Eyebrow(label)
    }
}

@Composable
private fun EntryRow(entry: JournalEntry, zone: ZoneId) {
    val at = "${abbreviatedDate(entry.at, zone)}, ${timeOfDay(entry.at, zone)}"
    val mood = entry.mood?.let { stringResource(R.string.mood_x, it) }
    GroupedRow(Modifier.testTag("journal-entry-${entry.id}")) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            Text(entry.content, style = MaterialTheme.typography.bodyLarge)
            Text(
                listOfNotNull(at, mood).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
    }
}

@Preview
@Composable
private fun JournalPreview() {
    KhepriTheme { JournalContent(JournalUiState(PageState(Loadable.Content(previewJournal))), onEvent = {}) }
}

internal val previewJournal =
    Journal(
        listOf(
            JournalEntry(
                "week",
                "Hard week, but the long run felt good.\n\nSlept badly on Tuesday; the knee is quiet again.",
                mood = 4,
                Instant.parse("2026-10-14T21:00:00Z"),
            ),
            JournalEntry("short", "Rest day.", mood = null, Instant.parse("2026-10-13T07:30:00Z")),
        ),
        MoodTrend(mood = 3.6, energy = 3.0, checkIns = 5),
    )
