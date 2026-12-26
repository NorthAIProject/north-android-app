package com.fernandocorreia.khepri.feature.progress.ui.page

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockPage

/** A pushed page of one answer under its [title]: its [content] once there is one. [tag] names it to tests. */
@Composable
internal fun <T> AnswerScreen(
    title: String,
    state: PageUiState<T>,
    onEvent: (PageEvent) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    PushedPage(title, onBack = { onEvent(PageEvent.Back) }, tag = tag, modifier = modifier) { inner ->
        BlockPage(
            state.answer,
            refreshing = state.pulling,
            onRefresh = { onEvent(PageEvent.Refresh) },
            onRetry = { onEvent(PageEvent.Retry) },
            tag = tag,
            modifier = inner,
            failedTitle = stringResource(R.string.this_did_not_load),
            content = content,
        )
    }
}

/** The frame of every page over Progress: Back, the title and the [actions]; the [body] takes the modifier it gets. */
@Composable
internal fun PushedPage(
    title: String,
    onBack: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    body: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        modifier = modifier.testTag("$tag-screen"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = { SectionTopBar(title, onBack, actions = actions) },
    ) { padding ->
        body(Modifier.padding(padding))
    }
}

/** Runs [reload] each time the page comes to the front, as iOS does when a view appears. */
@Composable
internal fun ReloadOnStart(reload: () -> Unit) {
    val current by rememberUpdatedState(reload)
    LifecycleStartEffect(Unit) {
        current()
        onStopOrDispose {}
    }
}
