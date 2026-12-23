package com.fernandocorreia.khepri.feature.training.ui.components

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
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.StalenessLine

/** A pushed page of one loaded thing, pulled to refresh: its [content] is drawn once there is something. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> SectionPage(
    title: String,
    page: PageState<T>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.(T) -> Unit,
) {
    Scaffold(
        modifier = modifier.testTag(tag),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = { SectionTopBar(title, onBack, actions = actions) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (val loaded = page.content) {
                Loadable.Loading ->
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center).testTag("$tag-loading"),
                        color = KhepriTheme.colors.signal,
                    )
                is Loadable.Failed -> ErrorState(loaded.error, onRetry = onRefresh)
                is Loadable.Content ->
                    PullToRefreshBox(loaded.refreshing, onRefresh, Modifier.fillMaxSize()) {
                        Column(
                            Modifier.fillMaxSize()
                                .testTag("$tag-scroll")
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = KhepriTheme.spacing.lg)
                                .padding(top = KhepriTheme.spacing.sm, bottom = KhepriTheme.spacing.xxl),
                            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
                        ) {
                            page.stale?.let { StalenessLine(it) }
                            content(loaded.value)
                        }
                    }
            }
        }
    }
}
