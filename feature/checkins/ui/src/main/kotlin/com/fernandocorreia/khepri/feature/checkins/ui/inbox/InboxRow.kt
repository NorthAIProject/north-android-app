package com.fernandocorreia.khepri.feature.checkins.ui.inbox

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxFiling
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxItem
import com.fernandocorreia.khepri.feature.checkins.ui.R as CheckInsR
import com.fernandocorreia.khepri.feature.checkins.ui.components.busy

/**
 * An item with where the coach would file it and why. A swipe towards the end files it there and one towards the start
 * dismisses it; its menu has every place.
 */
@Composable
internal fun InboxRow(
    item: InboxItem,
    hasGoals: Boolean,
    enabled: Boolean,
    onEvent: (InboxEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val suggested = item.suggestion?.filing
    val file = { filing: InboxFiling -> onEvent(InboxEvent.File(item.id, filing)) }
    val actions = buildList {
        if (suggested != null) {
            add(
                RowAction(stringResource(R.string.file_as_suggested), R.drawable.ic_check, "inbox-file-suggested") {
                    file(suggested)
                }
            )
        }
        add(
            RowAction(stringResource(R.string.journal), CheckInsR.drawable.ic_journal, "inbox-file-journal") {
                file(InboxFiling.Journal)
            }
        )
        add(
            RowAction(stringResource(R.string.knowledge), CheckInsR.drawable.ic_knowledge, "inbox-file-knowledge") {
                file(InboxFiling.Knowledge())
            }
        )
        if (hasGoals) {
            add(
                RowAction(stringResource(R.string.a_goal), CheckInsR.drawable.ic_goal, "inbox-file-goal") {
                    onEvent(InboxEvent.AskGoal(item.id))
                }
            )
        }
        add(
            RowAction(stringResource(R.string.dismiss), R.drawable.ic_delete, "inbox-dismiss", destructive = true) {
                onEvent(InboxEvent.Dismiss(item.id))
            }
        )
    }
    val swipe = suggested?.let {
        RowAction(stringResource(R.string.file), icon = null, "inbox-file-swipe") { file(it) }
    }
    ActionRow(
        item.text.lineSequence().first().take(SPOKEN_NAME),
        actions,
        "inbox-item-${item.id}",
        modifier.busy(!enabled),
        enabled = enabled,
        onSwipeToEnd = swipe,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            Text(
                item.text,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            Suggestion(item)
        }
    }
}

@Composable
private fun Suggestion(item: InboxItem) {
    val muted = KhepriTheme.colors.mutedForeground
    val suggestion = item.suggestion
    val why = suggestion?.why ?: stringResource(R.string.the_coach_is_still_looking_at_this_one)
    Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        suggestion?.filing?.let { IconLine(it.label(), it.icon(), muted) }
        Text(why, style = MaterialTheme.typography.bodySmall, color = muted)
    }
}

/** The place in a few words: "A note on Run a half marathon". */
@Composable
private fun InboxFiling.label(): String =
    when (this) {
        is InboxFiling.Goal ->
            title?.let { stringResource(R.string.a_note_on_x, it) } ?: stringResource(R.string.a_note_on_a_goal)
        is InboxFiling.Knowledge ->
            title?.let { stringResource(R.string.knowledge_x, it) } ?: stringResource(R.string.knowledge)
        InboxFiling.Journal -> stringResource(R.string.journal)
    }

@DrawableRes
private fun InboxFiling.icon(): Int =
    when (this) {
        is InboxFiling.Goal -> CheckInsR.drawable.ic_goal
        is InboxFiling.Knowledge -> CheckInsR.drawable.ic_knowledge
        InboxFiling.Journal -> CheckInsR.drawable.ic_journal
    }

private const val MAX_LINES = 4

/** How much of an item TalkBack says to tell its options from another's. */
private const val SPOKEN_NAME = 60

@Preview
@Composable
private fun InboxRowPreview() {
    KhepriTheme { InboxRow(previewInbox.items.first(), hasGoals = true, enabled = true, onEvent = {}) }
}
