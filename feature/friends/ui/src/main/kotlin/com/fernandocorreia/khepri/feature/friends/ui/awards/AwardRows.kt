package com.fernandocorreia.khepri.feature.friends.ui.awards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.groupedText
import com.fernandocorreia.khepri.core.ui.medal.CoinMedal
import com.fernandocorreia.khepri.core.ui.medal.MonthlyCoin
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.MonthlyChallenge
import com.fernandocorreia.khepri.feature.friends.ui.components.ProgressLine
import com.fernandocorreia.khepri.feature.friends.ui.components.SignalChip

/** The coin of a badge or of a month's challenge, grey until it is earned. TalkBack reads the name beside it. */
@Composable
internal fun AwardCoin(award: Award, size: Dp, modifier: Modifier = Modifier) {
    val monthly = award.monthly
    if (monthly == null) CoinMedal(award.id, award.area, size, modifier, locked = !award.isEarned)
    else MonthlyCoin(monthly.month, monthly.target, size, modifier, locked = !award.isEarned)
}

/** [isNew] is for one of your own that no device has celebrated. */
@Composable
internal fun AwardRow(award: Award, onClick: () -> Unit, modifier: Modifier = Modifier, isNew: Boolean = false) {
    GroupedRow(modifier.testTag("award-${award.id}"), onClick) {
        AwardCoin(award, 48.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(award.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                if (isNew) SignalChip(stringResource(R.string.new_text))
            }
            Muted(award.description)
            if (!award.isEarned) {
                ProgressLine(award.fraction)
                Muted(groupedText(R.string.x_of_x, award.progress, award.target))
            }
        }
    }
}

/** This month's challenge, in the server's words. */
@Composable
internal fun ChallengeRow(challenge: MonthlyChallenge, modifier: Modifier = Modifier, coin: Dp = 56.dp) {
    GroupedRow(modifier.testTag("monthly-challenge")) {
        MonthlyCoin(challenge.month, challenge.target, coin, locked = !challenge.met)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            Text(challenge.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Muted(challenge.goal)
            ProgressLine(challenge.fraction)
            if (challenge.met) {
                Text(
                    stringResource(R.string.challenge_met),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = KhepriTheme.colors.signal,
                )
            } else {
                Muted(challenge.progressText)
            }
        }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
}

@Preview
@Composable
private fun AwardRowsPreview() {
    KhepriTheme {
        GroupedSection {
            ChallengeRow(previewChallenge)
            AwardRow(previewFirstWorkout, onClick = {}, isNew = true)
            AwardRow(previewHundred, onClick = {})
        }
    }
}
