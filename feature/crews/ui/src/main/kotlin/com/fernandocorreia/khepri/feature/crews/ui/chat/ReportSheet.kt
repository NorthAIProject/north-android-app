package com.fernandocorreia.khepri.feature.crews.ui.chat

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ChoiceRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.feature.crews.domain.model.ReportReason
import com.fernandocorreia.khepri.feature.crews.ui.components.CrewSheet

/** Reports a message: one reason, and a note when there is more to say. */
@Composable
internal fun ReportSheet(chat: ChannelUiState?, onEvent: (ChannelEvent) -> Unit) {
    val title = stringResource(R.string.report_message)
    CrewSheet(chat?.reporting, title, onClose = { onEvent(ChannelEvent.CloseReport) }) { ReportForm(onEvent) }
}

@Composable
internal fun ReportForm(onEvent: (ChannelEvent) -> Unit, modifier: Modifier = Modifier) {
    var reason by rememberSaveable { mutableStateOf<ReportReason?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    Column(modifier.fillMaxWidth().imePadding().testTag("report")) {
        SheetHeader(stringResource(R.string.report_message), onCancel = { onEvent(ChannelEvent.CloseReport) })
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            GroupedSection(
                Modifier.selectableGroup(),
                footer = stringResource(R.string.the_message_disappears_for_you_right),
            ) {
                ReportReason.entries.forEach {
                    ChoiceRow(
                        stringResource(it.label()),
                        it == reason,
                        { reason = it },
                        Modifier.testTag("report-${it.key}"),
                    )
                }
            }
            KhepriTextField(
                note,
                { note = it },
                stringResource(R.string.anything_to_add_optional),
                Modifier.testTag("report-note"),
                singleLine = false,
                minLines = 2,
                maxLines = 5,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            ProminentButton(
                stringResource(R.string.send_report),
                { reason?.let { onEvent(ChannelEvent.Report(it, note)) } },
                Modifier.testTag("report-send"),
                enabled = reason != null,
            )
        }
    }
}

@StringRes
private fun ReportReason.label(): Int =
    when (this) {
        ReportReason.Spam -> R.string.spam
        ReportReason.Harassment -> R.string.harassment_or_bullying
        ReportReason.Hate -> R.string.hate
        ReportReason.Sexual -> R.string.sexual_content
        ReportReason.Violence -> R.string.violence_or_threats
        ReportReason.SelfHarm -> R.string.self_harm
        ReportReason.Other -> R.string.something_else
    }

@Preview
@Composable
private fun ReportFormPreview() {
    KhepriTheme { ReportForm(onEvent = {}) }
}
