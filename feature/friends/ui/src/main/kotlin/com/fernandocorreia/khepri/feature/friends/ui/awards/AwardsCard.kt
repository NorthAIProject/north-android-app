package com.fernandocorreia.khepri.feature.friends.ui.awards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.groupedText
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.Awards

/** What Progress shows of your awards, above its own rows. */
@Composable
fun ProgressAwards(viewModel: AwardsCardViewModel, modifier: Modifier = Modifier) {
    val awards by viewModel.state.collectAsStateWithLifecycle()
    AwardsCard(awards, viewModel::open, modifier)
}

/** How many badges are earned, the latest three, and this month's challenge. */
@Composable
internal fun AwardsCard(awards: Awards?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val isStacked = isLargeText()
    val latest = awards?.latestBadges.orEmpty()
    GroupedSection(modifier, header = stringResource(R.string.awards)) {
        GroupedRow(Modifier.testTag("awards-card"), onOpen) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
                Text(
                    if (awards == null) stringResource(R.string.awards)
                    else groupedText(R.string.earned_x_of_x, awards.badgesEarned, awards.badges),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (awards != null && awards.earned.isEmpty()) {
                    Text(
                        stringResource(R.string.finish_a_workout_check_in_or_hit_a_goal),
                        style = MaterialTheme.typography.bodySmall,
                        color = KhepriTheme.colors.mutedForeground,
                    )
                }
                if (isStacked) LatestCoins(latest)
            }
            if (!isStacked) LatestCoins(latest)
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.size(16.dp),
            )
        }
        awards?.challenge?.let { ChallengeRow(it, coin = 40.dp) }
    }
}

@Composable
private fun LatestCoins(awards: List<Award>) {
    if (awards.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        awards.forEach { AwardCoin(it, 36.dp) }
    }
}

@Preview
@Composable
private fun AwardsCardPreview() {
    KhepriTheme { AwardsCard(previewAwards, onOpen = {}) }
}
