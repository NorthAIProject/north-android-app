package com.fernandocorreia.khepri.feature.friends.ui.friends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.KudosButton
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.relativeTime
import com.fernandocorreia.khepri.feature.friends.domain.model.FeedItem
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.ui.R as FriendsR
import com.fernandocorreia.khepri.feature.friends.ui.awards.MomentCoins
import com.fernandocorreia.khepri.feature.friends.ui.components.SEPARATOR
import com.fernandocorreia.khepri.feature.friends.ui.components.WorkoutCardView
import java.time.Instant

/**
 * One moment: who, when, what, and kudos. The row opens the person; their workout, their awards and the kudos are
 * buttons of their own in it.
 */
@Composable
internal fun FeedRow(
    item: FeedItem,
    now: Instant,
    refusal: AppError?,
    onEvent: (FriendsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val handle = item.author.handle
    GroupedRow(
        modifier.testTag("feed-${item.id}"),
        onClick = handle?.let { { onEvent(FriendsEvent.Profile(it)) } },
        merged = handle != null,
        onClickLabel = stringResource(R.string.open_profile),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            Heading(item, now)
            Moment(item)
            item.workout?.let { card ->
                val open = handle?.let { { onEvent(FriendsEvent.Workout(item.author, card)) } }
                WorkoutCardView(card, Modifier.testTag("workout-${card.id}"), open)
            }
            if (item.awards.isNotEmpty()) MomentCoins(item.awards, { onEvent(FriendsEvent.OpenAward(it)) })
            if (item.mine) KudosCount(item.kudos)
            else KudosButton(item.kudos, item.kudoed, { onEvent(FriendsEvent.Kudos(item)) }, "kudos-${item.id}")
            refusal?.let { ErrorLine(it, "feed-error") }
        }
    }
}

@Composable
private fun Heading(item: FeedItem, now: Instant) {
    val name = if (item.mine) stringResource(R.string.you_2) else item.author.name
    val time = MaterialTheme.typography.bodySmall.toSpanStyle().copy(color = KhepriTheme.colors.mutedForeground)
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(name) }
            withStyle(time) { append(SEPARATOR + relativeTime(item.at, now, appLocale())) }
        },
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** What happened. A workout's card says what it took, so its line would say it twice. */
@Composable
private fun Moment(item: FeedItem) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (item.isRecap) {
                Icon(
                    painterResource(FriendsR.drawable.ic_recap),
                    contentDescription = null,
                    Modifier.size(20.dp),
                    tint = KhepriTheme.colors.signal,
                )
            }
            Text(item.title, style = MaterialTheme.typography.bodyMedium)
        }
        if (item.workout == null && item.detail.isNotEmpty()) {
            Text(
                item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
    }
}

/** What others gave your own moment; nothing until somebody does. */
@Composable
private fun KudosCount(kudos: Int) {
    if (kudos == 0) return
    val spoken = stringResource(R.string.x_kudos, kudos)
    Row(
        Modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val signal = KhepriTheme.colors.signal
        Icon(painterResource(R.drawable.ic_kudos_given), contentDescription = null, Modifier.size(18.dp), tint = signal)
        Text(kudos.toString(), style = MaterialTheme.typography.labelLarge, color = signal)
    }
}

@Preview
@Composable
private fun FeedRowPreview() {
    KhepriTheme { FeedRow(previewFeed.first(), previewNow, refusal = null, onEvent = {}) }
}
