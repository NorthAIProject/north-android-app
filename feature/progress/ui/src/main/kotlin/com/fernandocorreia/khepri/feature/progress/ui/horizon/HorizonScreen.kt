package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.DoneHeader
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PictureFrame
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SHARE_CARD_SCALE
import com.fernandocorreia.khepri.core.ui.ShareCardSize
import com.fernandocorreia.khepri.core.ui.copy
import com.fernandocorreia.khepri.core.ui.rememberPictureTaker
import com.fernandocorreia.khepri.core.ui.sharePicture
import com.fernandocorreia.khepri.core.ui.shareText
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.MeterBar
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsSection
import com.fernandocorreia.khepri.feature.progress.ui.components.shareText
import kotlinx.coroutines.launch

/**
 * iOS `HorizonScreen`: where training is heading. The day looked at on top, then how tired each muscle would be and
 * every forecast as a range on that day; the slider moves them all, and nothing about the future is one number. iOS
 * shows the muscles on the body figure, which comes with it. The loading bar has its room always, so nothing moves when
 * a what-if is asked.
 */
@Composable
fun HorizonScreen(viewModel: HorizonViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val horizon = state.horizon.value
    val lifts = remember(horizon) { horizon?.sharedLifts().orEmpty() }
    val disclaimer = horizon?.disclaimer.orEmpty()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val taker = rememberPictureTaker()
    val title = stringResource(R.string.where_this_is_heading)
    val words by rememberUpdatedState(inWords(lifts, disclaimer))
    CollectEffects(viewModel.effects) { share ->
        val uri = share.uri
        if (uri == null) context.shareText(words) else context.sharePicture(uri, title)
    }
    val share: () -> Unit = { scope.launch { viewModel.onEvent(HorizonEvent.Share(taker.png())) } }
    Box(modifier) {
        HorizonContent(state, viewModel::onEvent, onShare = share.takeIf { lifts.isNotEmpty() })
        if (lifts.isNotEmpty()) {
            PictureFrame(taker, ShareCardSize, SHARE_CARD_SCALE) { HorizonShareCard(lifts, disclaimer) }
        }
    }
}

/** [onShare] is null while there is nothing to share. */
@Composable
internal fun HorizonContent(
    state: HorizonUiState,
    onEvent: (HorizonEvent) -> Unit,
    modifier: Modifier = Modifier,
    onShare: (() -> Unit)? = null,
) {
    val spacing = KhepriTheme.spacing
    Column(modifier.fillMaxSize().testTag("horizon-sheet")) {
        DoneHeader(
            stringResource(R.string.horizon),
            { onEvent(HorizonEvent.Done) },
            "horizon-done",
            actions = {
                if (onShare != null) {
                    IconButton(onShare, Modifier.testTag("horizon-share")) {
                        Icon(painterResource(ProgressR.drawable.ic_share), stringResource(R.string.share))
                    }
                }
            },
        )
        Box(Modifier.fillMaxWidth().height(LOADING_HEIGHT)) {
            if (state.loading && state.horizon.value != null) {
                LinearProgressIndicator(
                    Modifier.fillMaxWidth().testTag("horizon-changing"),
                    color = KhepriTheme.colors.signal,
                    trackColor = KhepriTheme.colors.muted,
                )
            }
        }
        state.horizon.refreshError?.let {
            ErrorLine(it, "horizon-refresh-error", Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm))
        }
        when (val shown = state.horizon.shown) {
            Loadable.Loading ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.testTag("horizon-loading"), color = KhepriTheme.colors.signal)
                }
            is Loadable.Failed ->
                ErrorState(
                    shown.error,
                    onRetry = { onEvent(HorizonEvent.Retry) },
                    modifier = Modifier.testTag("horizon-failed"),
                    title = stringResource(R.string.could_not_load_2),
                )
            is Loadable.Content ->
                Column(
                    Modifier.fillMaxSize()
                        .testTag("horizon-scroll")
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = spacing.lg)
                        .padding(top = spacing.sm, bottom = spacing.xxl),
                    verticalArrangement = Arrangement.spacedBy(spacing.xl),
                ) {
                    if (shown.value.isReady) Ahead(shown.value, state, onEvent) else TooLittle(shown.value)
                }
        }
    }
}

/** The server's summary is of the plain forecast, so a what-if goes without. */
@Composable
private fun Ahead(horizon: Horizon, state: HorizonUiState, onEvent: (HorizonEvent) -> Unit) {
    state.day?.let { day ->
        DaySlider(horizon.days, day, onLookAt = { onEvent(HorizonEvent.LookAt(it)) })
        Muscles(horizon, day)
    }
    if (horizon.whatIf.isPlain && horizon.summary.isNotEmpty()) Summary(horizon.summary)
    GroupedSection(Modifier.testTag("horizon-forecasts")) {
        horizon.forecasts.forEach { ForecastRow(it, state.day?.offsetDays ?: 0, onEvent) }
    }
    if (horizon.lighterWeekReasons.isNotEmpty()) LighterWeek(horizon.lighterWeekReasons)
    WhatIfCard(state.whatIf, horizon.hasPlan, onEvent)
    QuietText(horizon.disclaimer)
}

/** The server's reading, behind the line that marks the coach's words. */
@Composable
private fun Summary(lines: List<String>) {
    Row(
        Modifier.height(IntrinsicSize.Min).semantics(mergeDescendants = true) {}.testTag("horizon-summary"),
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
    ) {
        VerticalDivider(Modifier.fillMaxHeight(), 2.dp, KhepriTheme.colors.agent.copy(alpha = RULE_ALPHA))
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            lines.forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = KhepriTheme.colors.agent)
            }
        }
    }
}

@Composable
private fun LighterWeek(reasons: List<String>) {
    StatsSection(title = null, modifier = Modifier.testTag("horizon-lighter-week")) {
        CardTitle(stringResource(R.string.a_lighter_week_is_worth_considering))
        reasons.forEach { reason ->
            Row(Modifier.semantics(mergeDescendants = true) {}) {
                BodyText(BULLET, Modifier.width(BULLET_WIDTH).clearAndSetSemantics {}, quiet = true)
                BodyText(reason, quiet = true)
            }
        }
        QuietText(stringResource(R.string.set_it_in_your_weekly_review_nothing))
    }
}

/**
 * Too little history to forecast anything. No slider and no numbers: a line drawn through three points would be a guess
 * with a chart. Instead, exactly what is missing, each as progress towards enough.
 */
@Composable
private fun TooLittle(horizon: Horizon) {
    Column(Modifier.testTag("horizon-too-little"), Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        Text(
            stringResource(R.string.not_enough_history_yet),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        BodyText(stringResource(R.string.a_forecast_needs_a_few_weeks_of_your_own), quiet = true)
    }
    horizon.needs.forEach { need ->
        Column(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        ) {
            BodyText(need.text)
            MeterBar(need.have.toDouble() / need.want.coerceAtLeast(1), color = KhepriTheme.colors.foreground)
        }
    }
}

@Composable
internal fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
}

private val LOADING_HEIGHT = 4.dp
private val BULLET_WIDTH = 16.dp
private const val BULLET = "•"
private const val RULE_ALPHA = 0.4f
