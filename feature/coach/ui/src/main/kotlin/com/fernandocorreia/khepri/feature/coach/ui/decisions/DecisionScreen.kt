package com.fernandocorreia.khepri.feature.coach.ui.decisions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionHeld

/** One decision, iOS's edit sheet as a screen of its own: the list or a link opens it, Save takes it back. */
@Composable
fun DecisionScreen(viewModel: DecisionViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DecisionContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun DecisionContent(state: DecisionUiState, onEvent: (DecisionEvent) -> Unit, modifier: Modifier = Modifier) {
    val form = state.form
    Scaffold(
        modifier = modifier.testTag("decision-screen"),
        containerColor = KhepriTheme.colors.background,
        topBar = {
            SectionTopBar(stringResource(R.string.decision), onBack = { onEvent(DecisionEvent.Back) }) {
                if (form != null) {
                    TextButton(
                        onClick = { onEvent(DecisionEvent.Save) },
                        enabled = form.canSave,
                        modifier = Modifier.testTag("decision-save"),
                    ) {
                        Text(stringResource(R.string.save), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            val decision = state.decision
            when {
                form != null ->
                    DecisionFields(
                        form,
                        asksHeld = true,
                        onChange = { onEvent(DecisionEvent.Changed(it)) },
                        modifier =
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
                    )
                decision is Loadable.Failed ->
                    ErrorState(
                        decision.error,
                        onRetry = { onEvent(DecisionEvent.Reload) },
                        title = stringResource(R.string.decision_did_not_load),
                    )
                else ->
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center).testTag("decision-loading"),
                        color = KhepriTheme.colors.signal,
                    )
            }
        }
    }
}

@Preview
@Composable
private fun DecisionContentPreview() {
    KhepriTheme {
        DecisionContent(
            DecisionUiState(
                form =
                    DecisionForm(
                        DecisionDraft(
                            title = "Run the half in December or March",
                            options = "December: sooner, colder. March: more base.",
                            held = DecisionHeld.Partly,
                        )
                    )
            ),
            onEvent = {},
        )
    }
}
