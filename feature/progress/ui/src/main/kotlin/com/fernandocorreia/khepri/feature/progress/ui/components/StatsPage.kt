package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR

/**
 * The scrolling page both screens draw: pulled to refresh in every state, with one line on top when a refresh failed
 * over content that stays, or one calm line for the whole page when the server has none of it yet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatsPage(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    unavailable: Boolean,
    refreshError: AppError?,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = KhepriTheme.spacing
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        if (unavailable) {
            OnTheirWay(scroll)
        } else {
            Column(
                Modifier.fillMaxSize()
                    .testTag("stats-scroll")
                    .verticalScroll(scroll)
                    .padding(horizontal = spacing.lg)
                    .padding(top = spacing.sm, bottom = spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(spacing.xl),
            ) {
                refreshError?.let {
                    QuietText(
                        it.description(),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("stats-refresh-error"),
                    )
                }
                content()
            }
        }
    }
}

/** The app is ahead of the server: nothing failed, and there is nothing to retry. */
@Composable
private fun OnTheirWay(scroll: ScrollState) {
    val spacing = KhepriTheme.spacing
    Column(
        Modifier.fillMaxSize().testTag("stats-unavailable").verticalScroll(scroll).padding(spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(ProgressR.drawable.ic_stats),
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = KhepriTheme.colors.mutedForeground,
        )
        Text(
            stringResource(R.string.training_stats_are_on_their_way),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.stats_on_their_way_body),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
    }
}
