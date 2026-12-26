package com.fernandocorreia.khepri.feature.friends.ui.leaderboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.core.ui.Segment
import com.fernandocorreia.khepri.core.ui.Segments
import com.fernandocorreia.khepri.core.ui.groupedText
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.XpSummary
import com.fernandocorreia.khepri.feature.friends.ui.components.NoteRow

/** Your level and what earned this week's XP, then you and your friends on four boards. */
@Composable
fun LeaderboardScreen(viewModel: LeaderboardViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LeaderboardContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun LeaderboardContent(
    state: LeaderboardUiState,
    onEvent: (LeaderboardEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionPage(
        stringResource(R.string.leaderboard),
        state.page,
        onBack = { onEvent(LeaderboardEvent.Back) },
        onRefresh = { onEvent(LeaderboardEvent.Refresh) },
        tag = "leaderboard",
        modifier = modifier,
        failedTitle = stringResource(R.string.the_leaderboard_did_not_load),
    ) { summary ->
        LevelCard(summary)
        EarnedSection(summary)
        Segments(
            Board.entries.map { Segment(it, stringResource(it.segment), "board-${it.name.lowercase()}") },
            state.selected,
            { onEvent(LeaderboardEvent.Pick(it)) },
        )
        BoardSection(state, onRetry = { onEvent(LeaderboardEvent.Refresh) })
        if (state.board?.sharing == false) JoinSection(state, onJoin = { onEvent(LeaderboardEvent.Join) })
    }
}

@Composable
private fun LevelCard(summary: XpSummary) {
    val level = summary.level
    GroupedSection(footer = stringResource(R.string.xp_comes_only_from_things_done_workouts)) {
        GroupedRow(Modifier.testTag("level")) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                Eyebrow(groupedText(R.string.level_x, level.number))
                Text(level.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                level.progress(summary.total)?.let { LevelBar(it) }
                Text(
                    levelCaption(summary.total, level),
                    style = MaterialTheme.typography.bodySmall,
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
        }
    }
}

/** The line under it says it in numbers, so TalkBack skips it. */
@Composable
private fun LevelBar(progress: Float) {
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        color = KhepriTheme.colors.signal,
        trackColor = KhepriTheme.colors.muted,
        drawStopIndicator = {},
    )
}

@Composable
private fun EarnedSection(summary: XpSummary) {
    GroupedSection(header = groupedText(R.string.x_xp_this_week, summary.weekTotal)) {
        summary.earned.forEach { earned ->
            GroupedRow {
                Text(kindLabel(earned.kind), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(
                    groupedText(R.string.x_x_xp, earned.count, earned.points),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
        }
    }
}

@Composable
private fun JoinSection(state: LeaderboardUiState, onJoin: () -> Unit) {
    GroupedSection(
        Modifier.testTag("board-hidden"),
        footer = stringResource(R.string.you_can_change_it_any_time_under_what),
    ) {
        NoteRow(stringResource(R.string.your_friends_dont_see_you_on_this_board))
        NavigationRow(
            stringResource(state.selected.joinLabel),
            onJoin,
            Modifier.testTag("board-join"),
            chevron = false,
            tint = KhepriTheme.colors.signal,
            enabled = !state.joining,
        )
        state.joinError?.let { ControlRow { ErrorLine(it, "join-error") } }
    }
}

@Preview
@Composable
private fun LeaderboardPreview() {
    KhepriTheme { LeaderboardContent(previewLeaderboard, onEvent = {}) }
}
