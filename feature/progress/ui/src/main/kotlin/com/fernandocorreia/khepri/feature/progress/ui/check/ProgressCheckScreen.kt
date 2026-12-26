package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.PageFrame
import com.fernandocorreia.khepri.core.ui.QuestionDialog
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.StalenessLine
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.busy
import com.fernandocorreia.khepri.core.ui.dayAndFullMonth
import com.fernandocorreia.khepri.core.ui.groupedShape
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.NothingHere

@Composable
fun ProgressCheckScreen(viewModel: ProgressCheckViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProgressCheckContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun ProgressCheckContent(
    state: ProgressCheckUiState,
    onEvent: (ProgressCheckEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.testTag("progress-check"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = {
            SectionTopBar(stringResource(R.string.progress_check), { onEvent(ProgressCheckEvent.Back) })
        },
    ) { padding ->
        PageFrame(
            state.page,
            onRefresh = { onEvent(ProgressCheckEvent.Refresh) },
            tag = "progress-check",
            modifier = Modifier.padding(padding),
        ) { checks ->
            Checks(checks, state, onEvent)
        }
    }
    (state.overlay as? CheckOverlay.Delete)?.let { DeleteQuestion(it.id, onEvent) }
}

@Composable
private fun Checks(checks: ProgressChecks, state: ProgressCheckUiState, onEvent: (ProgressCheckEvent) -> Unit) {
    val spacing = KhepriTheme.spacing
    LazyColumn(
        Modifier.fillMaxSize().testTag("progress-check-scroll"),
        contentPadding = PaddingValues(start = spacing.lg, end = spacing.lg, top = spacing.sm, bottom = spacing.xxl),
    ) {
        item(key = "about") {
            Column(Modifier.padding(bottom = spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
                state.page.stale?.let { StalenessLine(it) }
                AboutSection(checks.reminder.due, onEvent)
                ComparisonSection(checks, state, onEvent)
                ReminderSection(checks.reminder, state, onEvent)
            }
        }
        history(checks, state, onEvent)
    }
}

private fun LazyListScope.history(
    checks: ProgressChecks,
    state: ProgressCheckUiState,
    onEvent: (ProgressCheckEvent) -> Unit,
) {
    item(key = "header") {
        val spacing = KhepriTheme.spacing
        Eyebrow(
            stringResource(R.string.your_checks),
            Modifier.padding(horizontal = spacing.lg).padding(bottom = spacing.sm).semantics { heading() },
        )
    }
    if (checks.checks.isEmpty()) {
        item(key = "empty") {
            NothingHere(
                ProgressR.drawable.ic_progress_check,
                stringResource(R.string.no_checks_yet),
                stringResource(R.string.your_first_one_sets_the_starting_point),
                Modifier.testTag("progress-empty"),
            )
        }
    }
    val rows = checks.history
    itemsIndexed(rows, key = { _, (check) -> check.id }) { index, (check, readings) ->
        Column(Modifier.clip(groupedShape(index, rows.lastIndex))) {
            CheckRow(check, readings, state, onEvent)
            RefusalRow(state, CheckPart.Check(check.id))
            if (index < rows.lastIndex) HorizontalDivider(color = KhepriTheme.colors.hairline)
        }
    }
}

/** What a check is for, whether one is due, and the way to take one. */
@Composable
private fun AboutSection(due: Boolean, onEvent: (ProgressCheckEvent) -> Unit) {
    GroupedSection {
        GroupedRow {
            BodyText(stringResource(R.string.photos_weight_and_a_few_measurements_on), quiet = true)
        }
        if (due) {
            GroupedRow(Modifier.testTag("progress-due")) {
                IconLine(
                    stringResource(R.string.a_progress_check_is_due_whenever_suits),
                    ProgressR.drawable.ic_calendar,
                    KhepriTheme.colors.foreground,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        NavigationRow(
            stringResource(R.string.new_check),
            onClick = { onEvent(ProgressCheckEvent.New) },
            icon = painterResource(R.drawable.ic_add),
            chevron = false,
            tint = KhepriTheme.colors.signal,
            modifier = Modifier.testTag("progress-new"),
        )
    }
}

@Composable
private fun ReminderSection(
    reminder: CheckReminder,
    state: ProgressCheckUiState,
    onEvent: (ProgressCheckEvent) -> Unit,
) {
    val isPending = CheckPart.Reminder in state.pending
    val options = listOf(Cadence.Weekly, Cadence.Biweekly, Cadence.Monthly, null)
    GroupedSection(
        Modifier.busy(isPending),
        footer =
            reminder.next?.let { stringResource(R.string.next_check_x, dayAndFullMonth(it, appLocale())) }
                ?: stringResource(R.string.no_reminder_set),
    ) {
        MenuRow(
            stringResource(R.string.reminder),
            stringResource(reminder.cadence.label),
            options.map { it to stringResource(it.label) },
            reminder.cadence,
            state.overlay == CheckOverlay.Reminder,
            onOpen = { onEvent(ProgressCheckEvent.Show(CheckOverlay.Reminder)) },
            onDismiss = { onEvent(ProgressCheckEvent.Show(null)) },
            onPick = { onEvent(ProgressCheckEvent.Remind(it)) },
            tag = "progress-cadence",
            enabled = !isPending,
        )
        RefusalRow(state, CheckPart.Reminder)
    }
}

/** Why the last thing asked of [part] did not happen, as a row under it. */
@Composable
internal fun RefusalRow(state: ProgressCheckUiState, part: CheckPart, modifier: Modifier = Modifier) {
    val refusal = state.refusal?.takeIf { it.part == part } ?: return
    ControlRow(modifier) { ErrorLine(refusal.error, "progress-error") }
}

@Composable
private fun DeleteQuestion(id: String, onEvent: (ProgressCheckEvent) -> Unit) {
    val close = { onEvent(ProgressCheckEvent.Show(null)) }
    QuestionDialog(
        title = stringResource(R.string.delete_this_check),
        text = stringResource(R.string.its_photos_are_deleted_too_this_cannot),
        onDismiss = close,
        confirm = {
            DialogAnswer(
                stringResource(R.string.delete),
                "progress-delete-confirm",
                { onEvent(ProgressCheckEvent.Delete(id)) },
                destructive = true,
            )
        },
        dismiss = { DialogAnswer(stringResource(R.string.cancel), "progress-delete-cancel", close) },
    )
}

@Preview
@Composable
private fun ProgressCheckPreview() {
    KhepriTheme { ProgressCheckContent(previewCheckState, onEvent = {}) }
}
