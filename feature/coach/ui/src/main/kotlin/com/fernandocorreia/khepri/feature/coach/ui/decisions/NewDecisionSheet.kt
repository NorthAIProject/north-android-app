package com.fernandocorreia.khepri.feature.coach.ui.decisions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.hideFully
import com.fernandocorreia.khepri.core.ui.R

/** iOS's New Decision sheet. It slides away before it leaves, closed by state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewDecisionSheet(form: DecisionForm?, onEvent: (DecisionsEvent) -> Unit, modifier: Modifier = Modifier) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    var last by remember { mutableStateOf<DecisionForm?>(null) }
    LaunchedEffect(form == null) { if (form == null) sheetState.hideFully().also { last = null } }
    if (form != null) last = form
    val shown = form ?: last ?: return
    val pane = stringResource(R.string.new_decision)
    ModalBottomSheet(
        onDismissRequest = { onEvent(DecisionsEvent.CloseForm) },
        modifier =
            modifier.semantics {
                testTagsAsResourceId = true
                paneTitle = pane
            },
        sheetState = sheetState,
        containerColor = KhepriTheme.colors.card,
        contentColor = KhepriTheme.colors.cardForeground,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { onEvent(DecisionsEvent.CloseForm) },
                    modifier = Modifier.testTag("decision-cancel"),
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Text(
                    stringResource(R.string.new_decision),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                TextButton(
                    onClick = { onEvent(DecisionsEvent.Save) },
                    enabled = shown.canSave,
                    modifier = Modifier.testTag("decision-save"),
                ) {
                    Text(stringResource(R.string.save), fontWeight = FontWeight.SemiBold)
                }
            }
            DecisionFields(
                shown,
                asksHeld = false,
                onChange = { onEvent(DecisionsEvent.FormChanged(it)) },
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
    }
}
