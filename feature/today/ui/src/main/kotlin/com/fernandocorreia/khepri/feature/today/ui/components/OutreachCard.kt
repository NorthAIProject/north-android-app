package com.fernandocorreia.khepri.feature.today.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.domain.model.Outreach

/** iOS `OutreachCard`: what the coach said first today, with the answers it offers or what the answer did. */
@Composable
internal fun OutreachCard(
    message: Outreach,
    sending: Boolean,
    error: AppError?,
    onAnswer: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SurfaceCard(modifier.testTag("coach-outreach"), contentPadding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Eyebrow(stringResource(R.string.from_your_coach), color = KhepriTheme.colors.signal)
            Text(message.body, style = MaterialTheme.typography.bodyMedium)
            error?.let { ErrorLine(it, "outreach-error") }
            if (message.actions.isNotEmpty()) {
                CardAnswers(
                    message.actions.map { CardAnswer(answerTitle(it), "outreach-$it") { onAnswer(it) } },
                    enabled = !sending,
                )
            } else message.outcome?.let { CheckedLine(it) }
        }
    }
}

/** An answer this build does not know reads as the server wrote it. */
@Composable
private fun answerTitle(action: String): String =
    when (action) {
        "undo" -> stringResource(R.string.undo)
        "lighter" -> stringResource(R.string.take_it_lighter)
        "keep" -> stringResource(R.string.keep_the_plan)
        "today" -> stringResource(R.string.do_it_today)
        "tomorrow" -> stringResource(R.string.tomorrow)
        "let_go" -> stringResource(R.string.let_it_go)
        "done" -> stringResource(R.string.done)
        else -> action
    }

@Preview
@Composable
private fun OutreachCardPreview() {
    KhepriTheme {
        OutreachCard(
            Outreach("1", "missed_session", "Upper B didn't happen. Today is free.", listOf("today", "let_go"), null),
            sending = false,
            error = null,
            onAnswer = {},
        )
    }
}
