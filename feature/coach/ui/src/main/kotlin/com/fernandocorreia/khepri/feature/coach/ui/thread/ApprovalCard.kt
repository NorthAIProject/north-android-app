package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR

private const val EDGE_ALPHA = 0.3f

/** The coach wants to change something and waits for a yes. While the answer is on its way, both buttons wait. */
@Composable
internal fun ApprovalCard(
    approval: ToolApproval,
    busy: Boolean,
    onDecide: (approve: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val agent = KhepriTheme.colors.agent
    Surface(
        modifier = modifier.fillMaxWidth().testTag("approval-card"),
        shape = RoundedCornerShape(KhepriTheme.radii.large),
        color = KhepriTheme.colors.card,
        contentColor = KhepriTheme.colors.cardForeground,
        border = BorderStroke(1.dp, agent.copy(alpha = EDGE_ALPHA)),
    ) {
        Column(Modifier.padding(KhepriTheme.spacing.xl), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) { heading() },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(CoachR.drawable.ic_hand), null, tint = agent, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(R.string.your_coach_wants_to),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = agent,
                )
            }
            approval.calls.forEach { call -> Text(call.summary, style = MaterialTheme.typography.bodyMedium) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { onDecide(false) },
                    enabled = !busy,
                    shape = RoundedCornerShape(KhepriTheme.radii.control),
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("approval-not-now"),
                ) {
                    Text(stringResource(R.string.not_now), textAlign = TextAlign.Center)
                }
                ProminentButton(
                    text = if (busy) stringResource(R.string.allowing) else stringResource(R.string.allow),
                    onClick = { onDecide(true) },
                    loading = busy,
                    modifier = Modifier.weight(1f).testTag("approval-allow"),
                )
            }
        }
    }
}

@Preview
@Composable
private fun ApprovalCardPreview() {
    KhepriTheme {
        ApprovalCard(
            ToolApproval("m1", listOf(ApprovalCall("update_plan", "Move Thursday's run to Friday"))),
            busy = false,
            onDecide = {},
        )
    }
}
