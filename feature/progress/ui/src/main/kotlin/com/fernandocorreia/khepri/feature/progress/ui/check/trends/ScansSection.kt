package com.fernandocorreia.khepri.feature.progress.ui.check.trends

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.DateDialog
import com.fernandocorreia.khepri.core.ui.DateRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.busy
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyScan
import com.fernandocorreia.khepri.feature.progress.domain.model.NumberProblem
import com.fernandocorreia.khepri.feature.progress.domain.model.ScanMethod
import com.fernandocorreia.khepri.feature.progress.ui.check.DeleteQuestion
import com.fernandocorreia.khepri.feature.progress.ui.check.label
import com.fernandocorreia.khepri.feature.progress.ui.check.withUnit
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import java.util.Locale

/** Results of real scans: what there is, and a new one under it. They move no estimate. */
@Composable
internal fun ScansSection(
    scans: List<BodyScan>?,
    state: TrendsUiState,
    onEvent: (TrendsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedSection(
        modifier.testTag("trends-scans"),
        header = stringResource(R.string.progress_scans),
        footer = stringResource(R.string.progress_scans_help),
    ) {
        if (scans == null) {
            ControlRow {
                ErrorLine(AppError.InvalidResponse, "scans-unread", onRetry = { onEvent(TrendsEvent.Refresh) })
            }
        }
        scans.orEmpty().sortedByDescending { it.scannedOn }.forEach { ScanRow(it, state.isPending, onEvent) }
        NewScan(state, onEvent)
    }
}

@Composable
private fun ScanRow(scan: BodyScan, isPending: Boolean, onEvent: (TrendsEvent) -> Unit) {
    val locale = appLocale()
    val date = abbreviatedDate(scan.scannedOn, locale)
    ActionRow(
        date,
        listOf(
            RowAction(stringResource(R.string.delete), R.drawable.ic_delete, "scan-delete", destructive = true) {
                onEvent(TrendsEvent.Show(TrendsOverlay.Delete(scan)))
            }
        ),
        "scan-${scan.id}",
        Modifier.busy(isPending),
        enabled = !isPending,
    ) {
        Column(Modifier.weight(1f)) {
            BodyText("${stringResource(scan.method.label)} ${scan.percentText(locale)}")
            QuietText(date)
        }
    }
}

@Composable
private fun NewScan(state: TrendsUiState, onEvent: (TrendsEvent) -> Unit) {
    val draft = state.draft
    DateRow(
        stringResource(R.string.date),
        draft.scannedOn ?: state.today,
        onOpen = { onEvent(TrendsEvent.Show(TrendsOverlay.Calendar)) },
        tag = "scan-date",
    )
    MenuRow(
        stringResource(R.string.progress_scan_method),
        stringResource(draft.method.label),
        ScanMethod.entries.map { it to stringResource(it.label) },
        draft.method,
        state.overlay == TrendsOverlay.Method,
        onOpen = { onEvent(TrendsEvent.Show(TrendsOverlay.Method)) },
        onDismiss = { onEvent(TrendsEvent.Show(null)) },
        onPick = { onEvent(TrendsEvent.Draft(draft.copy(method = it))) },
        tag = "scan-method",
    )
    ControlRow {
        KhepriTextField(
            value = draft.text,
            onValueChange = { onEvent(TrendsEvent.Draft(draft.copy(text = it))) },
            label = withUnit(stringResource(R.string.progress_trend_fat), "%"),
            error = draft.problem?.text(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onEvent(TrendsEvent.AddScan) }),
            modifier = Modifier.testTag("scan-percent"),
        )
    }
    state.error?.let { ControlRow { ErrorLine(it, "scan-error") } }
    NavigationRow(
        stringResource(R.string.progress_scan_add),
        onClick = { onEvent(TrendsEvent.AddScan) },
        icon = painterResource(R.drawable.ic_add),
        chevron = false,
        tint = KhepriTheme.colors.signal,
        enabled = !state.isPending && draft.text.isNotBlank(),
        modifier = Modifier.testTag("scan-add"),
    )
}

@Composable
private fun NumberProblem.text(): String =
    when (this) {
        NumberProblem.NotANumber -> stringResource(R.string.progress_error_number)
        NumberProblem.OutOfBounds ->
            stringResource(R.string.progress_error_range, wholeNumber(ScanDraft.LEAST), wholeNumber(ScanDraft.MOST))
    }

/** What stands open over the page. */
@Composable
internal fun ScanQuestions(state: TrendsUiState, onEvent: (TrendsEvent) -> Unit) {
    val close = { onEvent(TrendsEvent.Show(null)) }
    when (val overlay = state.overlay) {
        TrendsOverlay.Calendar ->
            DateDialog(
                state.draft.scannedOn ?: state.today,
                latest = state.today,
                onDismiss = close,
                onPick = {
                    onEvent(TrendsEvent.Draft(state.draft.copy(scannedOn = it.takeIf { day -> day != state.today })))
                },
            )
        is TrendsOverlay.Delete ->
            DeleteQuestion(
                R.string.progress_scan_delete_title,
                R.string.progress_scan_delete_body,
                onClose = close,
                onDelete = { onEvent(TrendsEvent.DeleteScan(overlay.scan.id)) },
            )
        TrendsOverlay.Metric,
        TrendsOverlay.Method,
        null -> Unit
    }
}

/** A scan is a measurement, so it is one number: "17.2%". */
internal fun BodyScan.percentText(locale: Locale): String = "${upToOneDecimal(bodyFatPct, locale)}%"
