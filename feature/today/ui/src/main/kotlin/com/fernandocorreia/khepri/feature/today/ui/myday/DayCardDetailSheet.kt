package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.ui.today.TodayEvent

/**
 * iOS's card sheet: the card's [kind] in detail. A sheet is its own window, so it sets `testTagsAsResourceId` again for
 * UI Automator. Dismissing it sends [TodayEvent.CloseCard].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayCardDetailSheet(
    kind: DayCardKind,
    day: Day,
    fastAction: ActionState,
    onEvent: (TodayEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = { onEvent(TodayEvent.CloseCard) },
        modifier = modifier.semantics { testTagsAsResourceId = true },
        sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden),
        containerColor = KhepriTheme.colors.card,
        contentColor = KhepriTheme.colors.cardForeground,
    ) {
        DayCardDetail(kind, day, fastAction, onEvent, Modifier.verticalScroll(rememberScrollState()))
    }
}

/** The sheet's content: the kind's title with Done, then its detail. */
@Composable
internal fun DayCardDetail(
    kind: DayCardKind,
    day: Day,
    fastAction: ActionState,
    onEvent: (TodayEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = KhepriTheme.spacing
    Column(
        modifier
            .fillMaxWidth()
            .testTag("day-sheet-${kind.tag}")
            .padding(horizontal = spacing.lg)
            .padding(bottom = spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(kind.title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { onEvent(TodayEvent.CloseCard) }, modifier = Modifier.testTag("day-sheet-done")) {
                Text(stringResource(R.string.done), color = KhepriTheme.colors.signal, fontWeight = FontWeight.SemiBold)
            }
        }
        when (kind) {
            DayCardKind.Fast -> FastDetail(day, fastAction, onEvent)
            DayCardKind.Streak -> StreakDetail(day, onCheckIn = { onEvent(TodayEvent.OpenCheckIn) })
            else -> ReadOnlyDetail(kind, day)
        }
    }
}

@Composable
private fun FastDetail(day: Day, fastAction: ActionState, onEvent: (TodayEvent) -> Unit) {
    DetailColumn {
        day.fast?.let { fast ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ShrinkingText(clock(fast.elapsedMinutes), MaterialTheme.typography.displaySmall)
                val phase = phaseName(fast.phase)?.let { stringResource(it) }
                if (phase != null) Quiet(stringResource(R.string.x_target_x_h, phase, fast.targetHours))
            }
        }
        val running = fastAction == ActionState.Running
        when (fastControls(day)) {
            FastControls.End ->
                ProminentButton(
                    stringResource(R.string.end_the_fast),
                    onClick = { onEvent(TodayEvent.StopFast) },
                    loading = running,
                    modifier = Modifier.testTag("fast-stop"),
                )
            FastControls.Start ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FAST_PRESETS.forEach { hours ->
                        OutlinedButton(
                            onClick = { onEvent(TodayEvent.StartFast(hours)) },
                            enabled = !running,
                            modifier = Modifier.weight(1f).testTag("fast-start-$hours"),
                        ) {
                            ShrinkingText(stringResource(R.string.x_h_3, hours), MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            FastControls.None -> Unit
        }
        if (fastAction is ActionState.Failed) {
            Text(
                fastAction.error.description(),
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.destructive,
                modifier = Modifier.testTag("fast-error"),
            )
        }
    }
}

@Composable
private fun StreakDetail(day: Day, onCheckIn: () -> Unit) {
    DetailColumn {
        Text(stringResource(R.string.x_days_in_a_row_with_a_check_in, day.streak))
        ProminentButton(
            stringResource(R.string.check_in),
            onClick = onCheckIn,
            modifier = Modifier.testTag("day-sheet-check-in"),
        )
    }
}

/** A detail's lines, spaced as the sheet spaces its sections. */
@Composable
internal fun DetailColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
}

@Preview
@Composable
private fun DayCardDetailPreview() {
    KhepriTheme {
        DayCardDetail(
            DayCardKind.Fast,
            previewDay(),
            ActionState.Idle,
            onEvent = {},
        )
    }
}
