package com.fernandocorreia.khepri.feature.today.ui.quickadd

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.durationText
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry

/** iOS's plain button in a form: a row that adds what the rows over it hold. */
@Composable
internal fun AddActionRow(label: String, onAdd: () -> Unit, enabled: Boolean, tag: String) {
    val focus = LocalFocusManager.current
    NavigationRow(
        label,
        onClick = {
            focus.clearFocus()
            onAdd()
        },
        chevron = false,
        tint = KhepriTheme.colors.signal,
        enabled = enabled,
        modifier = Modifier.testTag(tag),
    )
}

/**
 * What became of the last thing added in [section]: on its way, in, or why not. TalkBack says it as it changes: the row
 * is what it follows, as a live region that only just came is not read.
 */
@Composable
internal fun NoteRow(section: AddSection, note: AddNote?, modifier: Modifier = Modifier) {
    if (note == null) return
    val tag = "note-${section.name.lowercase()}"
    ControlRow(modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        when (note) {
            AddNote.Sending ->
                CircularProgressIndicator(
                    Modifier.size(18.dp).testTag("$tag-sending"),
                    color = KhepriTheme.colors.signal,
                    strokeWidth = 2.dp,
                )
            is AddNote.Logged ->
                IconLine(
                    note.words(),
                    R.drawable.ic_check,
                    KhepriTheme.colors.signal,
                    Modifier.testTag(tag),
                )
            is AddNote.Refused -> ErrorLine(note.error, "$tag-error")
        }
    }
}

@Composable
private fun AddNote.Logged.words(): String {
    val what =
        when (val entry = entry) {
            is DayEntry.Water -> stringResource(R.string.x_ml, entry.ml)
            is DayEntry.Caffeine -> CaffeinePreset.entries.find { it.key == entry.preset }.name(entry.preset)
            is DayEntry.CaffeineAmount -> entry.name ?: stringResource(R.string.x_mg, entry.mg)
            is DayEntry.Supplement -> {
                val name = SupplementPreset.entries.find { it.key == entry.preset }?.let { stringResource(it.label) }
                stringResource(R.string.x_x_8, entry.count, name ?: entry.preset)
            }
            is DayEntry.ScreenTime -> durationText(entry.minutes)
            is DayEntry.NewTracker -> entry.name
            is DayEntry.TrackerDone ->
                return label?.let { stringResource(R.string.done_today_x, it) } ?: stringResource(R.string.done_today)
        }
    return "$what · ${stringResource(R.string.logged)}"
}

@Composable private fun CaffeinePreset?.name(key: String): String = if (this == null) key else stringResource(label)

@Preview
@Composable
private fun AddPartsPreview() {
    KhepriTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            NoteRow(AddSection.Water, AddNote.Logged(DayEntry.Water(ml = 250)))
        }
    }
}
