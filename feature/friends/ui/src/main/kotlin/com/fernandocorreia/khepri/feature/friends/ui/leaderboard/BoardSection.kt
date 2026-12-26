package com.fernandocorreia.khepri.feature.friends.ui.leaderboard

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.BoardEntry
import com.fernandocorreia.khepri.feature.friends.ui.components.Initials
import com.fernandocorreia.khepri.feature.friends.ui.components.NoteRow
import com.fernandocorreia.khepri.feature.friends.ui.components.ShareInviteRow
import com.fernandocorreia.khepri.feature.friends.ui.components.atHandle

@Composable
internal fun BoardSection(state: LeaderboardUiState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val board = state.board
    GroupedSection(modifier.testTag("board"), header = stringResource(state.selected.label)) {
        board?.entries?.forEach { EntryRow(it, state.selected) }
        if (board != null && board.entries.size <= 1) {
            NoteRow(stringResource(R.string.only_you_so_far_friends_appear_here_once))
            state.inviteUrl?.let { ShareInviteRow(it) }
        }
        val error = state.boardError
        when {
            error != null -> ControlRow { ErrorLine(error, "board-error", onRetry = onRetry) }
            board == null -> LoadingRow()
        }
    }
}

@Composable
private fun LoadingRow() {
    ControlRow {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                Modifier.padding(KhepriTheme.spacing.md).size(24.dp).testTag("board-loading"),
                color = KhepriTheme.colors.signal,
            )
        }
    }
}

/** The place, who, their level when it is shared, and the number, which goes under the name at large text. */
@Composable
private fun EntryRow(entry: BoardEntry, board: Board) {
    val isStacked = isLargeText()
    GroupedRow(Modifier.testTag("entry-${entry.person.id}")) {
        Text(
            entry.rank.toString(),
            Modifier.widthIn(min = 20.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.End,
        )
        Initials(entry.person.name, letters = 1)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            EntryName(entry)
            EntryDetail(entry)
            if (isStacked) EntryValue(entry, board)
        }
        if (!isStacked) EntryValue(entry, board)
    }
}

@Composable
private fun EntryName(entry: BoardEntry) {
    val you = stringResource(R.string.you)
    Text(
        buildAnnotatedString {
            append(entry.person.name)
            if (entry.me) {
                withStyle(SpanStyle(KhepriTheme.colors.mutedForeground, fontWeight = FontWeight.Normal)) {
                    append(" $you")
                }
            }
        },
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (entry.me) FontWeight.SemiBold else FontWeight.Normal,
    )
}

/** The handle, and the level when it is shared: beside the number it would squeeze the name on a phone. */
@Composable
private fun EntryDetail(entry: BoardEntry) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        entry.person.handle?.let {
            Text(
                atHandle(it),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
        entry.levelTitle?.let {
            Text(
                it,
                Modifier.border(1.dp, KhepriTheme.colors.border, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun EntryValue(entry: BoardEntry, board: Board) {
    Text(board.valueText(entry.value), style = MaterialTheme.typography.bodyMedium)
}

@Preview
@Composable
private fun BoardPreview() {
    KhepriTheme { BoardSection(previewLeaderboard, onRetry = {}) }
}
