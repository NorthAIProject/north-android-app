package com.fernandocorreia.khepri.feature.coach.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR

/** Stands in for the Coach tab when AI data sharing is off (iOS `AIOffView`). */
@Composable
internal fun AiOffView(onReview: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp).testTag("ai-off"),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(CoachR.drawable.ic_sparkles),
            contentDescription = null,
            tint = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.size(40.dp),
        )
        Text(
            stringResource(R.string.ai_is_off),
            style = MaterialTheme.typography.titleLarge,
            color = KhepriTheme.colors.foreground,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.the_coach_needs_to_send_your_data_to_ai),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onReview, modifier = Modifier.testTag("ai-off-review")) {
            Text(
                stringResource(R.string.review_ai_data_sharing),
                color = KhepriTheme.colors.signal,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview
@Composable
private fun AiOffViewPreview() {
    KhepriTheme { AiOffView(onReview = {}) }
}
