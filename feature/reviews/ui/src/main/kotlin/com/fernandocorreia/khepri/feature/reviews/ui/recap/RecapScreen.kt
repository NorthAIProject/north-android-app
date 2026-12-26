package com.fernandocorreia.khepri.feature.reviews.ui.recap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.DoneHeader
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PictureFrame
import com.fernandocorreia.khepri.core.ui.QuestionDialog
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SHARE_CARD_SCALE
import com.fernandocorreia.khepri.core.ui.Segment
import com.fernandocorreia.khepri.core.ui.Segments
import com.fernandocorreia.khepri.core.ui.ShareCardSize
import com.fernandocorreia.khepri.core.ui.rememberPictureTaker
import com.fernandocorreia.khepri.core.ui.sharePicture
import com.fernandocorreia.khepri.core.ui.shareText
import com.fernandocorreia.khepri.feature.reviews.domain.model.Recap
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange
import com.fernandocorreia.khepri.feature.reviews.ui.R as ReviewsR
import java.time.ZoneId
import kotlinx.coroutines.launch

/** The last 7 or 30 days, to look back on and to share. */
@Composable
fun RecapScreen(viewModel: RecapViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val taker = rememberPictureTaker()
    val title = stringResource(state.range.heading)
    val words by rememberUpdatedState(state.recap?.inWords(state.range).orEmpty())
    CollectEffects(viewModel.effects) { share ->
        val uri = share.uri
        if (uri == null) context.shareText(words) else context.sharePicture(uri, title, words)
    }
    Box(modifier) {
        RecapContent(
            state,
            viewModel::onEvent,
            onShare = { scope.launch { viewModel.onEvent(RecapEvent.Share(taker.png())) } },
        )
        state.recap?.let { recap ->
            PictureFrame(taker, ShareCardSize, SHARE_CARD_SCALE) { RecapShareCard(recap, state.range) }
        }
    }
}

@Composable
internal fun RecapContent(
    state: RecapUiState,
    onEvent: (RecapEvent) -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().testTag("recap")) {
        DoneHeader(stringResource(state.range.heading), { onEvent(RecapEvent.Done) }, "recap-done")
        Segments(
            RecapRange.entries.map { Segment(it, stringResource(it.title), "recap-${it.name.lowercase()}") },
            state.range,
            { onEvent(RecapEvent.Pick(it)) },
            Modifier.padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm),
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val shown = state.page.content) {
                Loadable.Loading ->
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center).testTag("recap-loading"),
                        color = KhepriTheme.colors.signal,
                    )
                is Loadable.Failed ->
                    ErrorState(
                        shown.error,
                        onRetry = { onEvent(RecapEvent.Retry) },
                        modifier = Modifier.testTag("recap-failed"),
                        title = stringResource(R.string.could_not_load_2),
                    )
                is Loadable.Content -> RecapPage(shown.value, state.zone)
            }
        }
        if (state.recap != null) {
            ShareBar(state.post, state.isPosting, onShare = onShare, onPost = { onEvent(RecapEvent.Post) })
        }
    }
    if (state.isAsking) FriendsCannotSeeIt(onEvent)
}

@Composable
private fun RecapPage(recap: Recap, zone: ZoneId) {
    Column(
        Modifier.fillMaxSize()
            .testTag("recap-scroll")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
    ) {
        IconLine(
            stringResource(R.string.x_private_to_you, recap.period()),
            ReviewsR.drawable.ic_lock,
            KhepriTheme.colors.mutedForeground,
        )
        RecapTiles(recap)
        DailyActivity(recap)
        if (recap.highlights.isNotEmpty()) Highlights(recap.highlights, zone)
    }
}

@Composable
private fun FriendsCannotSeeIt(onEvent: (RecapEvent) -> Unit) {
    QuestionDialog(
        title = stringResource(R.string.friends_cant_see_it_yet),
        text = stringResource(R.string.recaps_show_with_your_training_and_youre),
        onDismiss = { onEvent(RecapEvent.NotNow) },
        confirm = {
            DialogAnswer(
                stringResource(R.string.share_training_and_post),
                "recap-share-training",
                { onEvent(RecapEvent.ShareTrainingAndPost) },
            )
        },
        dismiss = {
            DialogAnswer(stringResource(R.string.not_now), "recap-not-now", { onEvent(RecapEvent.NotNow) })
        },
    )
}

@Preview
@Composable
private fun RecapPreview() {
    KhepriTheme { RecapContent(previewRecapState, onEvent = {}, onShare = {}) }
}
