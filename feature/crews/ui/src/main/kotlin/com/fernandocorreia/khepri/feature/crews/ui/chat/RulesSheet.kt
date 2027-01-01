package com.fernandocorreia.khepri.feature.crews.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.crews.ui.R as CrewsR
import com.fernandocorreia.khepri.feature.crews.ui.components.CrewSheet

/**
 * The crew rules, agreed to once before the first post. There is only "I agree"; put away, the message waits, and the
 * next one asks again.
 */
@Composable
internal fun RulesSheet(rules: RulesState?, onEvent: (ChannelEvent) -> Unit) {
    CrewSheet(rules, stringResource(R.string.crew_rules), onClose = { onEvent(ChannelEvent.CloseRules) }) {
        Rules(it, onAgree = { onEvent(ChannelEvent.AcceptRules) })
    }
}

@Composable
internal fun Rules(rules: RulesState, onAgree: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .testTag("crew-rules")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = KhepriTheme.spacing.xxl)
            .padding(bottom = KhepriTheme.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
    ) {
        Icon(
            painterResource(CrewsR.drawable.ic_hand),
            contentDescription = null,
            Modifier.size(40.dp),
            tint = KhepriTheme.colors.signal,
        )
        Text(
            stringResource(R.string.crew_rules),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(stringResource(R.string.no_hate_harassment_sexual_content), style = MaterialTheme.typography.bodyLarge)
        rules.error?.let { ErrorLine(it, "crew-rules-error") }
        ProminentButton(
            stringResource(R.string.i_agree),
            onAgree,
            Modifier.testTag("crew-rules-agree"),
            loading = rules.isAccepting,
        )
    }
}

@Preview
@Composable
private fun RulesPreview() {
    KhepriTheme { Rules(RulesState(), onAgree = {}) }
}
