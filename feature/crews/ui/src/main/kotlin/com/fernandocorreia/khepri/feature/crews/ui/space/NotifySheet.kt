package com.fernandocorreia.khepri.feature.crews.ui.space

import androidx.annotation.StringRes
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ChoiceRow
import com.fernandocorreia.khepri.core.ui.FormSave
import com.fernandocorreia.khepri.core.ui.FormSheet
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.crews.domain.model.NotifyLevel
import com.fernandocorreia.khepri.feature.crews.ui.components.CrewSheet
import com.fernandocorreia.khepri.feature.crews.ui.components.previewReader
import com.fernandocorreia.khepri.feature.crews.ui.components.weekdayAndTime
import java.time.ZonedDateTime

/** What this crew may notify you about, and for how long to keep it quiet. */
@Composable
internal fun NotifySheet(form: NotifyForm?, now: ZonedDateTime, onEvent: (CrewSpaceEvent) -> Unit) {
    val title = stringResource(R.string.notifications)
    CrewSheet(form, title, onClose = { onEvent(CrewSpaceEvent.CloseNotify) }) { NotifyChoices(it, now, onEvent) }
}

@Composable
internal fun NotifyChoices(
    form: NotifyForm,
    now: ZonedDateTime,
    onEvent: (CrewSpaceEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    FormSheet(
        title = stringResource(R.string.notifications),
        save = FormSave(ready = true, form.isSaving, form.error),
        onSave = { onEvent(CrewSpaceEvent.SaveNotify) },
        onCancel = { onEvent(CrewSpaceEvent.CloseNotify) },
        tag = "crew-notify",
        modifier = modifier,
    ) {
        GroupedSection(Modifier.selectableGroup()) {
            NotifyLevel.entries.forEach { level ->
                ChoiceRow(
                    stringResource(level.label()),
                    level == form.level,
                    { onEvent(CrewSpaceEvent.EditNotify { it.copy(level = level) }) },
                    Modifier.testTag("notify-${level.name.lowercase()}"),
                    enabled = !form.isSaving,
                )
            }
        }
        GroupedSection(Modifier.selectableGroup(), header = stringResource(R.string.mute)) {
            form.mutes.forEachIndexed { index, mute ->
                ChoiceRow(
                    muteLabel(mute, now),
                    mute == form.mute,
                    { onEvent(CrewSpaceEvent.EditNotify { it.copy(mute = mute) }) },
                    Modifier.testTag("mute-$index"),
                    enabled = !form.isSaving,
                )
            }
        }
    }
}

@StringRes
private fun NotifyLevel.label(): Int =
    when (this) {
        NotifyLevel.All -> R.string.all_messages
        NotifyLevel.Mentions -> R.string.mentions_and_replies
        NotifyLevel.Nothing -> R.string.nothing
    }

@Composable
private fun muteLabel(mute: Mute, now: ZonedDateTime): String =
    when (mute) {
        is Mute.Current -> stringResource(R.string.muted_until_x, weekdayAndTime(mute.until, now))
        Mute.Off -> stringResource(R.string.dont_mute)
        Mute.Hour -> stringResource(R.string.for_an_hour)
        Mute.Day -> stringResource(R.string.for_a_day)
        else -> stringResource(R.string.for_a_week)
    }

@Preview
@Composable
private fun NotifyChoicesPreview() {
    val form = NotifyForm(NotifyLevel.All, Mute.Off, Mute.choices(null, previewReader.now.toInstant()))
    KhepriTheme { NotifyChoices(form, previewReader.now, onEvent = {}) }
}
