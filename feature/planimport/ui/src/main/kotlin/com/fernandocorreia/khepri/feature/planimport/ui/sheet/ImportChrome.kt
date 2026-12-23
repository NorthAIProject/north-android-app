package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.OverageDialog
import com.fernandocorreia.khepri.core.ui.QuestionDialog
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.sectionTopBarColors

/** Cancel, or Skip while another plan waits; the title; Save once there is a draft. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ImportTopBar(title: String, state: PlanImportUiState, onEvent: (PlanReviewEvent) -> Unit) {
    TopAppBar(
        title = {
            ShrinkingText(title, style = LocalTextStyle.current, fontWeight = null, minShrink = 0.45f)
        },
        navigationIcon = {
            TextButton(
                onClick = { onEvent(PlanReviewEvent.Close) },
                enabled = state.busy == null,
                modifier = Modifier.testTag("import-close"),
            ) {
                Text(stringResource(if (state.isLast) R.string.cancel else R.string.skip))
            }
        },
        actions = {
            if (state.page != ImportPage.Start) {
                TextButton(
                    onClick = { onEvent(PlanReviewEvent.Save) },
                    enabled = state.canSave,
                    modifier = Modifier.testTag("import-save"),
                ) {
                    Text(stringResource(R.string.save), fontWeight = FontWeight.SemiBold)
                }
            }
        },
        windowInsets = WindowInsets(0),
        colors = sectionTopBarColors(),
    )
}

/** Shown over the sheet while a file is read or a plan saved; it takes every touch meant for what is under it. */
@Composable
internal fun BoxScope.ProgressCard(busy: ImportBusy) {
    Box(
        Modifier.matchParentSize().background(KhepriTheme.colors.background.copy(alpha = VEIL)).pointerInput(Unit) {
            awaitEachGesture { awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
        },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = KhepriTheme.colors.card,
            contentColor = KhepriTheme.colors.cardForeground,
            shadowElevation = KhepriTheme.spacing.xs,
            modifier = Modifier.padding(KhepriTheme.spacing.xxl),
        ) {
            Column(
                Modifier.padding(KhepriTheme.spacing.xxl).testTag("import-progress").semantics(
                    mergeDescendants = true
                ) {
                    liveRegion = LiveRegionMode.Polite
                },
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = KhepriTheme.colors.signal)
                Text(
                    busy.title(),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                if (busy == ImportBusy.Reading) {
                    Text(
                        stringResource(R.string.a_document_or_photo_can_take_up_to_a),
                        style = MaterialTheme.typography.bodyMedium,
                        color = KhepriTheme.colors.mutedForeground,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportBusy.title(): String =
    stringResource(
        when (this) {
            ImportBusy.Reading -> R.string.reading_your_plan
            ImportBusy.Building -> R.string.building_your_plan
            ImportBusy.Saving -> R.string.saving
        }
    )

/** What stops to ask: a plan over its target, and Back on a draft. */
@Composable
internal fun ImportDialogs(state: PlanImportUiState, onEvent: (PlanReviewEvent) -> Unit) {
    val overage = state.overage
    if (overage != null) {
        OverageDialog(
            overage,
            title = stringResource(R.string.over_your_target),
            tag = "import",
            onSaveAnyway = { onEvent(PlanReviewEvent.SaveAnyway) },
            onDismiss = { onEvent(PlanReviewEvent.CloseOverage) },
        )
    } else if (state.confirmsDiscard) {
        QuestionDialog(
            title = stringResource(R.string.plan_import_discard_title),
            text = stringResource(R.string.plan_import_discard_text),
            onDismiss = { onEvent(PlanReviewEvent.KeepChecking) },
            confirm = {
                DialogAnswer(
                    stringResource(R.string.discard),
                    "import-discard",
                    onClick = { onEvent(PlanReviewEvent.Discard) },
                    destructive = true,
                )
            },
            dismiss = {
                DialogAnswer(
                    stringResource(R.string.plan_import_keep),
                    "import-keep",
                    onClick = { onEvent(PlanReviewEvent.KeepChecking) },
                )
            },
        )
    }
}

private const val VEIL = 0.6f
