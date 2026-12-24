package com.fernandocorreia.khepri.feature.today.ui.dailypost

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.Haptic
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.perform
import com.fernandocorreia.khepri.core.ui.shortWeekdayAndDate
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPost
import com.fernandocorreia.khepri.feature.today.ui.R as TodayR

/** One post: its day, who wrote it, the text, and what to do with it. [onAsk] is for today's only, as iOS. */
@Composable
internal fun PostCard(
    post: DailyPost,
    isToday: Boolean,
    refusal: AppError?,
    onKudos: () -> Unit,
    modifier: Modifier = Modifier,
    onAsk: (() -> Unit)? = null,
) {
    val type = MaterialTheme.typography
    SurfaceCard(modifier.testTag("post-${post.id}"), contentPadding = KhepriTheme.spacing.lg) {
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Eyebrow(shortWeekdayAndDate(post.date, appLocale()))
                if (post.aiGenerated) AiBadge()
            }
            Text(
                post.title,
                style = if (isToday) type.titleLarge else type.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            post.paragraphs.forEach {
                Text(
                    it,
                    style = if (isToday) type.bodyLarge else type.bodyMedium,
                    color = if (isToday) KhepriTheme.colors.foreground else KhepriTheme.colors.mutedForeground,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
            ) {
                KudosButton(post, onKudos)
                if (onAsk != null) {
                    OutlinedButton(onClick = onAsk, modifier = Modifier.testTag("daily-post-ask-coach")) {
                        IconAndText(TodayR.drawable.ic_ask_coach, stringResource(R.string.ask_the_coach_about_this))
                    }
                }
            }
            refusal?.let { ErrorLine(it, "post-error") }
        }
    }
}

@Composable
private fun AiBadge() {
    val spoken = stringResource(R.string.written_by_ai)
    Row(
        Modifier.background(KhepriTheme.colors.muted, CircleShape)
            .padding(horizontal = KhepriTheme.spacing.sm, vertical = 3.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_sparkles), contentDescription = null, Modifier.size(14.dp))
        Text(stringResource(R.string.ai_written), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun KudosButton(post: DailyPost, onClick: () -> Unit) {
    val view = LocalView.current
    val action = stringResource(if (post.kudoed) R.string.take_back_kudos else R.string.give_kudos)
    val count = stringResource(R.string.kudos_count, post.kudos)
    val tint = if (post.kudoed) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground
    OutlinedButton(
        onClick = {
            if (!post.kudoed) view.perform(Haptic.Success)
            onClick()
        },
        modifier = Modifier.testTag("kudos-${post.id}"),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = tint),
    ) {
        IconAndText(
            if (post.kudoed) TodayR.drawable.ic_kudos_given else TodayR.drawable.ic_kudos,
            if (post.kudos > 0) post.kudos.toString() else stringResource(R.string.kudos),
            Modifier.clearAndSetSemantics {
                contentDescription = action
                stateDescription = count
            },
            tint,
        )
    }
}

@Composable
private fun IconAndText(
    @DrawableRes icon: Int,
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(text, color = color)
    }
}

@Preview
@Composable
private fun PostCardPreview() {
    KhepriTheme { PostCard(previewPosts.earlier.first(), isToday = false, refusal = null, onKudos = {}) }
}
