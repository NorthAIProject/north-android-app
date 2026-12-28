package com.fernandocorreia.khepri.feature.friends.ui.awards

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.friends.domain.model.Award

/** The coins of one moment, three at most, and how many more there are. Each opens its award. */
@Composable
internal fun MomentCoins(awards: List<Award>, onOpen: (Award) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        awards.take(MOMENT_COINS).forEach { CoinButton(it, 48.dp, { onOpen(it) }) }
        if (awards.size > MOMENT_COINS) {
            Text(
                stringResource(R.string.x_more, awards.size - MOMENT_COINS),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
    }
}

/** All the coins of a profile, sideways. */
@Composable
internal fun CoinStrip(awards: List<Award>, onOpen: (Award) -> Unit, modifier: Modifier = Modifier) {
    GroupedRow(modifier, merged = false) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
            items(awards, key = Award::id) { CoinButton(it, 52.dp, { onOpen(it) }) }
        }
    }
}

@Composable
private fun CoinButton(award: Award, size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .testTag("award-${award.id}")
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = award.name }
    ) {
        AwardCoin(award, size)
    }
}

private const val MOMENT_COINS = 3

@Preview
@Composable
private fun CoinStripPreview() {
    KhepriTheme { GroupedSection { CoinStrip(previewAwards.newest, onOpen = {}) } }
}
