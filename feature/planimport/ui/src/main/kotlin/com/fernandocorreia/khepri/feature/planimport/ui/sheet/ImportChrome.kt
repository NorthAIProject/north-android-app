package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.sectionTopBarColors

/** Cancel, or Skip while another plan waits; the title; Save once there is a draft. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ImportTopBar(state: PlanImportUiState, onEvent: (PlanImportEvent) -> Unit) {
    val title = if (state.page is ImportPage.Meal) R.string.import_meal_plan else R.string.import_plan
    TopAppBar(
        title = {
            ShrinkingText(stringResource(title), style = LocalTextStyle.current, fontWeight = null, minShrink = 0.45f)
        },
        navigationIcon = {
            TextButton(
                onClick = { onEvent(PlanImportEvent.Close) },
                enabled = state.busy == null,
                modifier = Modifier.testTag("import-close"),
            ) {
                Text(stringResource(if (state.isLast) R.string.cancel else R.string.skip))
            }
        },
        actions = {
            if (state.page != ImportPage.Start) {
                TextButton(
                    onClick = { onEvent(PlanImportEvent.Save) },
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
                    stringResource(if (busy == ImportBusy.Reading) R.string.reading_your_plan else R.string.saving),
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

/** What stops to ask: a plan over its target, and Back on a draft. */
@Composable
internal fun ImportDialogs(state: PlanImportUiState, onEvent: (PlanImportEvent) -> Unit) {
    val overage = state.overage
    if (overage != null) {
        Ask(
            title = stringResource(R.string.over_your_target),
            text = overage.explanation(),
            onDismiss = { onEvent(PlanImportEvent.CloseOverage) },
            confirm = {
                if (overage.canConfirm) {
                    Answer(stringResource(R.string.save_anyway), "import-save-anyway", destructive = true) {
                        onEvent(PlanImportEvent.SaveAnyway)
                    }
                } else {
                    Answer(stringResource(R.string.ok), "import-overage-ok") { onEvent(PlanImportEvent.CloseOverage) }
                }
            },
            dismiss = {
                if (overage.canConfirm) {
                    Answer(stringResource(R.string.cancel), "import-overage-cancel") {
                        onEvent(PlanImportEvent.CloseOverage)
                    }
                }
            },
        )
    } else if (state.confirmsDiscard) {
        Ask(
            title = stringResource(R.string.plan_import_discard_title),
            text = stringResource(R.string.plan_import_discard_text),
            onDismiss = { onEvent(PlanImportEvent.KeepChecking) },
            confirm = {
                Answer(stringResource(R.string.discard), "import-discard", destructive = true) {
                    onEvent(PlanImportEvent.Discard)
                }
            },
            dismiss = {
                Answer(stringResource(R.string.plan_import_keep), "import-keep") {
                    onEvent(PlanImportEvent.KeepChecking)
                }
            },
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Ask(
    title: String,
    text: String,
    onDismiss: () -> Unit,
    confirm: @Composable () -> Unit,
    dismiss: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = confirm,
        dismissButton = dismiss,
        // A dialog is its own window: the activity's resource-id switch does not reach it.
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = { Text(title) },
        text = { Text(text) },
        containerColor = KhepriTheme.colors.surface,
        titleContentColor = KhepriTheme.colors.foreground,
        textContentColor = KhepriTheme.colors.mutedForeground,
    )
}

@Composable
private fun Answer(text: String, tag: String, destructive: Boolean = false, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Text(text, color = if (destructive) KhepriTheme.colors.destructive else KhepriTheme.colors.signal)
    }
}

private const val VEIL = 0.6f
