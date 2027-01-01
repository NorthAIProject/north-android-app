package com.fernandocorreia.khepri.feature.crews.ui.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.ProgressLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.busy
import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMember
import com.fernandocorreia.khepri.feature.crews.ui.components.checkInStreak
import com.fernandocorreia.khepri.feature.crews.ui.components.previewAna
import com.fernandocorreia.khepri.feature.crews.ui.components.previewBoard
import com.fernandocorreia.khepri.feature.crews.ui.components.previewMe

/**
 * One member's day and week. Anybody but you can be blocked, which asks first; the owner can take them out, which does
 * not, as they can come back with the link.
 */
@Composable
internal fun MemberRow(
    member: CrewMember,
    challenge: Challenge?,
    canRemove: Boolean,
    enabled: Boolean,
    onEvent: (CrewBoardEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val remove = stringResource(R.string.remove)
    val block = stringResource(R.string.block)
    val actions = buildList {
        if (member.isMe) return@buildList
        if (canRemove) {
            add(RowAction(remove, null, "member-remove", destructive = true) { onEvent(CrewBoardEvent.Remove(member)) })
        }
        add(RowAction(block, null, "member-block", destructive = true) { onEvent(CrewBoardEvent.AskToBlock(member)) })
    }
    val name = if (member.isMe) stringResource(R.string.you_2) else member.name
    ActionRow(name, actions, "member-${member.id}", modifier.busy(!enabled), enabled = enabled) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                if (member.isOwner) Detail(stringResource(R.string.owner))
            }
            Detail(checkInStreak(member.streak))
            if (challenge != null) Week(member.weekProgress, challenge.target)
        }
        Day(member)
    }
}

@Composable
private fun Detail(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
}

@Composable
private fun Week(done: Int, target: Int) {
    ProgressLine(done.coerceAtMost(target).toFloat() / target)
    val spoken = stringResource(R.string.x_of_x, done, target)
    Detail("$done/$target", Modifier.semantics { contentDescription = spoken })
}

@Composable
private fun Day(member: CrewMember) {
    Row(horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        if (member.workedOut) {
            Icon(
                painterResource(R.drawable.ic_run),
                stringResource(R.string.trained_today),
                tint = KhepriTheme.colors.train,
            )
        }
        if (member.checkedIn) {
            Icon(
                painterResource(R.drawable.ic_check_circle),
                stringResource(R.string.checked_in),
                tint = KhepriTheme.colors.signal,
            )
        } else {
            Icon(
                painterResource(R.drawable.ic_circle),
                stringResource(R.string.not_checked_in_yet),
                tint = KhepriTheme.colors.mutedForeground,
            )
        }
    }
}

@Preview
@Composable
private fun MemberPreview() {
    KhepriTheme {
        Column {
            MemberRow(previewMe, previewBoard.challenge, canRemove = true, enabled = true, onEvent = {})
            MemberRow(previewAna, previewBoard.challenge, canRemove = true, enabled = true, onEvent = {})
        }
    }
}
