package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock

/**
 * The body of a page that is one answer: waiting, failed with Try Again, or its [content] in a column that scrolls,
 * pulled to refresh in every state. A refresh that failed says so in one line over content that stays. [tag] names the
 * page to tests.
 */
@Composable
internal fun <T> BlockPage(
    block: StatsBlock<T>,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
    failedTitle: String? = null,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    val spacing = KhepriTheme.spacing
    BlockFrame(block, refreshing, onRefresh, onRetry, tag, modifier, failedTitle) { value ->
        Column(
            Modifier.fillMaxSize()
                .testTag("$tag-scroll")
                .verticalScroll(scroll)
                .padding(horizontal = spacing.lg)
                .padding(top = spacing.sm, bottom = spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(spacing.xl),
        ) {
            block.refreshError?.let { RefreshError(it, tag) }
            content(value)
        }
    }
}

/** [BlockPage] for [content] that scrolls by itself, which shows [StatsBlock.refreshError] too. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> BlockFrame(
    block: StatsBlock<T>,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    failedTitle: String? = null,
    content: @Composable (T) -> Unit,
) {
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        when (val shown = block.shown) {
            Loadable.Loading ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.testTag("$tag-loading"), color = KhepriTheme.colors.signal)
                }
            is Loadable.Failed -> ErrorState(shown.error, onRetry, Modifier.testTag("$tag-failed"), title = failedTitle)
            is Loadable.Content -> content(shown.value)
        }
    }
}

/** One quiet line, read out when it appears: what is under it is older than it should be. */
@Composable
internal fun RefreshError(error: AppError, tag: String, modifier: Modifier = Modifier) {
    QuietText(
        error.description(),
        modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("$tag-refresh-error"),
    )
}
