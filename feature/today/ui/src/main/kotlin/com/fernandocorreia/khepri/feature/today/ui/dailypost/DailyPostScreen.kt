package com.fernandocorreia.khepri.feature.today.ui.dailypost

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPost
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPosts
import com.fernandocorreia.khepri.feature.today.ui.R as TodayR
import java.time.LocalDate

/** One short read on training, food, sleep or wellbeing, written by AI once a day and the same for everyone. */
@Composable
fun DailyPostScreen(viewModel: DailyPostViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DailyPostContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun DailyPostContent(
    state: DailyPostUiState,
    onEvent: (DailyPostEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionPage(
        title = stringResource(R.string.daily_post),
        page = state.page,
        onBack = { onEvent(DailyPostEvent.Back) },
        onRefresh = { onEvent(DailyPostEvent.Refresh) },
        tag = "daily-post",
        modifier = modifier,
    ) { posts ->
        val today = posts.today
        if (today == null) NoneYet()
        else {
            PostCard(
                today,
                isToday = true,
                state.refusal(today),
                onKudos = { onEvent(DailyPostEvent.Kudos(today)) },
                onAsk = { onEvent(DailyPostEvent.AskCoach(today)) },
            )
        }
        if (posts.earlier.isNotEmpty()) {
            Eyebrow(
                stringResource(R.string.earlier_posts),
                Modifier.padding(top = KhepriTheme.spacing.sm).semantics { heading() },
            )
            posts.earlier.forEach { post ->
                key(post.id) {
                    PostCard(
                        post,
                        isToday = false,
                        state.refusal(post),
                        onKudos = { onEvent(DailyPostEvent.Kudos(post)) },
                    )
                }
            }
        }
        Text(
            stringResource(R.string.written_by_ai_and_reviewed_automatically),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
        )
    }
}

private fun DailyPostUiState.refusal(post: DailyPost) = refused?.takeIf { it.first == post.id }?.second

@Composable
private fun NoneYet() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = KhepriTheme.spacing.xxl).testTag("daily-post-none"),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(TodayR.drawable.ic_newspaper),
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = KhepriTheme.colors.mutedForeground,
        )
        Text(
            stringResource(R.string.no_post_yet_today),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.todays_post_is_still_being_written_check),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview
@Composable
private fun DailyPostPreview() {
    KhepriTheme { DailyPostContent(DailyPostUiState(PageState(Loadable.Content(previewPosts))), onEvent = {}) }
}

internal val previewPosts =
    DailyPosts(
        today =
            DailyPost(
                "p1",
                LocalDate.of(2026, 11, 26),
                "Water before meals",
                "A glass of water before you eat is a small habit that is easy to keep.\n\n" +
                    "Put one by the plate when you set the table. You will drink it without thinking about it.",
                aiGenerated = true,
                kudos = 3,
                kudoed = true,
            ),
        earlier =
            listOf(
                DailyPost(
                    "p2",
                    LocalDate.of(2026, 11, 25),
                    "A steadier bedtime",
                    "Going to bed at the same hour does more for most people than an extra half hour on Sundays.",
                    aiGenerated = true,
                    kudos = 0,
                    kudoed = false,
                )
            ),
    )
