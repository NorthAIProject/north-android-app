package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.hideFully
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.ui.today.TodayEvent

/**
 * iOS's card sheet: the [open] card in detail. A sheet is its own window, so it sets `testTagsAsResourceId` again for
 * UI Automator. Dismissing it sends [TodayEvent.CloseCard]. Closed by state (Done, a saved fast, Check in), it slides
 * away still showing its card before it leaves, even when a drag, a scrim tap or Back takes it on the way; reopened
 * while it slides, it comes back up. The card is dropped only once the sheet is hidden: `hideFully` throws only when
 * the card is reopened, and then the card must stay for `show`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayCardDetailSheet(
    open: DayCardKind?,
    day: Day,
    sheet: DaySheet,
    onEvent: (TodayEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    var lastOpen by remember { mutableStateOf<DayCardKind?>(null) }
    LaunchedEffect(open) {
        if (open != null) {
            val interrupted = lastOpen != null
            lastOpen = open
            if (interrupted) sheetState.show()
        } else {
            sheetState.hideFully()
            lastOpen = null
        }
    }
    val kind = open ?: lastOpen ?: return
    ModalBottomSheet(
        onDismissRequest = { onEvent(TodayEvent.CloseCard) },
        modifier = modifier.semantics { testTagsAsResourceId = true },
        sheetState = sheetState,
        containerColor = KhepriTheme.colors.card,
        contentColor = KhepriTheme.colors.cardForeground,
    ) {
        DayCardDetail(kind, day, sheet, onEvent, Modifier.verticalScroll(rememberScrollState()))
    }
}

/** The sheet's content: the kind's title with Done, then its detail. */
@Composable
internal fun DayCardDetail(
    kind: DayCardKind,
    day: Day,
    sheet: DaySheet,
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
            DayCardKind.Fast -> FastDetail(day, sheet, onEvent)
            DayCardKind.Streak -> StreakDetail(day, onCheckIn = { onEvent(TodayEvent.OpenCheckIn) })
            else -> ReadOnlyDetail(kind, day, sheet.zone)
        }
    }
}

@Composable
private fun FastDetail(day: Day, sheet: DaySheet, onEvent: (TodayEvent) -> Unit) {
    DetailColumn {
        day.fast?.let { fast ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ShrinkingText(clock(fast.elapsedMinutes), MaterialTheme.typography.displaySmall)
                val phase = phaseName(fast.phase)?.let { stringResource(it) }
                if (phase != null) Quiet(stringResource(R.string.x_target_x_h, phase, fast.targetHours))
            }
        }
        val running = sheet.fastAction == ActionState.Running
        when (fastControls(day)) {
            FastControls.End ->
                ProminentButton(
                    stringResource(R.string.end_the_fast),
                    onClick = { onEvent(TodayEvent.StopFast) },
                    loading = running,
                    modifier = Modifier.testTag("fast-stop"),
                )
            FastControls.Start -> FastPresets(starting = sheet.startingHours.takeIf { running }, running, onEvent)
        }
        val action = sheet.fastAction
        if (action is ActionState.Failed) {
            Text(
                action.error.description(),
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.destructive,
                modifier = Modifier.testTag("fast-error"),
            )
        }
    }
}

/**
 * iOS's start presets, four to a row, or two from font scale [TWO_PER_ROW_SCALE] so the labels never cramp. While a
 * start saves every preset is off and the one being started ([starting]) spins.
 */
@Composable
private fun FastPresets(starting: Int?, running: Boolean, onEvent: (TodayEvent) -> Unit) {
    val perRow = if (LocalDensity.current.fontScale >= TWO_PER_ROW_SCALE) 2 else FAST_PRESETS.size
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = perRow,
    ) {
        FAST_PRESETS.forEach { hours ->
            val label = stringResource(R.string.x_h_3, hours)
            OutlinedButton(
                onClick = { onEvent(TodayEvent.StartFast(hours)) },
                enabled = !running,
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = KhepriTheme.colors.signal.copy(alpha = TINT_ALPHA),
                        contentColor = KhepriTheme.colors.signalText,
                    ),
                border =
                    BorderStroke(
                        1.dp,
                        KhepriTheme.colors.signal.copy(alpha = if (running) DIM_ALPHA else BORDER_ALPHA),
                    ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).testTag("fast-start-$hours"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val spinning = hours == starting
                    ShrinkingText(
                        label,
                        MaterialTheme.typography.labelLarge,
                        modifier = Modifier.alpha(if (spinning) 0f else 1f),
                    )
                    if (spinning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp).semantics { contentDescription = label },
                            color = KhepriTheme.colors.signal,
                            trackColor = KhepriTheme.colors.signal.copy(alpha = TINT_ALPHA),
                            strokeWidth = 2.dp,
                        )
                    }
                }
            }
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
        DayCardDetail(DayCardKind.Fast, previewDay(), DaySheet(), onEvent = {})
    }
}

private const val TWO_PER_ROW_SCALE = 1.5f

private const val TINT_ALPHA = 0.10f
private const val BORDER_ALPHA = 0.35f
private const val DIM_ALPHA = 0.15f
