package com.fernandocorreia.khepri.feature.progress.ui.goals.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.relativeTime
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalNote
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import java.time.Instant

/** What moved the goal, the latest first, as told at [now]. */
@Composable
internal fun NoteSection(
    notes: List<GoalNote>,
    now: Instant,
    onEvent: (GoalEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedSection(
        modifier,
        header = stringResource(R.string.progress),
        footer = stringResource(R.string.notes_are_how_your_coach_knows_a_goal_is),
    ) {
        NavigationRow(
            stringResource(R.string.add_a_note),
            onClick = { onEvent(GoalEvent.AddNote) },
            icon = painterResource(ProgressR.drawable.ic_write),
            chevron = false,
            tint = KhepriTheme.colors.signal,
            modifier = Modifier.testTag("goal-add-note"),
        )
        notes.forEach { note -> key(note.id) { NoteRow(note, now) } }
    }
}

@Composable
private fun NoteRow(note: GoalNote, now: Instant) {
    GroupedRow(Modifier.testTag("goal-note-${note.id}")) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            Text(note.text, style = MaterialTheme.typography.bodyLarge)
            val progress = note.progress?.let { stringResource(R.string.x_x_10, it) }
            Text(
                listOfNotNull(relativeTime(note.writtenAt, now, appLocale()), progress).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
    }
}
