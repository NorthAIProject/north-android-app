package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/**
 * A pushed page of one loaded thing, pulled to refresh: its [content] is drawn once there is something, and
 * [failedTitle] says what did not load.
 */
@Composable
public fun <T> SectionPage(
    title: String,
    page: PageState<T>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    failedTitle: String? = null,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    Scaffold(
        modifier = modifier.testTag(tag),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = { SectionTopBar(title, onBack, actions = actions) },
    ) { padding ->
        PageBody(page, onRefresh, tag, Modifier.padding(padding), failedTitle, content)
    }
}

/** What a [SectionPage] shows under its bar, for a page that is one part of a screen. */
@Composable
public fun <T> PageBody(
    page: PageState<T>,
    onRefresh: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    failedTitle: String? = null,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    PageFrame(page, onRefresh, tag, modifier, failedTitle) { value ->
        Column(
            Modifier.fillMaxSize()
                .testTag("$tag-scroll")
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KhepriTheme.spacing.lg)
                .padding(top = KhepriTheme.spacing.sm, bottom = KhepriTheme.spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            page.stale?.let { StalenessLine(it) }
            content(value)
        }
    }
}

/**
 * Waiting, failed, or [content] pulled to refresh. For a page that scrolls by itself: a long one, in a lazy list, which
 * shows [PageState.stale] too.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun <T> PageFrame(
    page: PageState<T>,
    onRefresh: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    failedTitle: String? = null,
    content: @Composable (T) -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        when (val loaded = page.content) {
            Loadable.Loading ->
                CircularProgressIndicator(
                    Modifier.align(Alignment.Center).testTag("$tag-loading"),
                    color = KhepriTheme.colors.signal,
                )
            is Loadable.Failed -> ErrorState(loaded.error, onRetry = onRefresh, title = failedTitle)
            is Loadable.Content ->
                PullToRefreshBox(loaded.refreshing, onRefresh, Modifier.fillMaxSize()) { content(loaded.value) }
        }
    }
}
