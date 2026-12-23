package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsNeed
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock

/** A headed card with its [notes] under it, as an iOS list section. */
@Composable
internal fun StatsSection(
    title: String?,
    modifier: Modifier = Modifier,
    notes: List<String> = emptyList(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = KhepriTheme.spacing
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        title?.let { Eyebrow(it, Modifier.padding(horizontal = spacing.xs).semantics { heading() }) }
        SurfaceCard(contentPadding = spacing.lg) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.md), content = content)
        }
        notes.forEach { QuietText(it, Modifier.padding(horizontal = spacing.xs)) }
    }
}

/**
 * What [block] shows: its content, or that it is loading, not on the server yet, or failed with its own Try Again.
 * [tag] names the block to tests.
 */
@Composable
internal fun <T> BlockContent(
    block: StatsBlock<T>,
    tag: String,
    onRetry: () -> Unit,
    content: @Composable (T) -> Unit,
) {
    when (val shown = block.shown) {
        Loadable.Loading ->
            Column(
                Modifier.fillMaxWidth().padding(vertical = KhepriTheme.spacing.lg).testTag("$tag-loading"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = KhepriTheme.colors.signal)
            }
        is Loadable.Failed ->
            if (shown.error is AppError.NotFound) {
                BodyText(
                    stringResource(R.string.not_available_yet_it_will_show_up_here),
                    Modifier.testTag("$tag-missing"),
                    quiet = true,
                )
            } else {
                Failed(shown.error, tag, onRetry)
            }
        is Loadable.Content -> content(shown.value)
    }
}

@Composable
private fun Failed(error: AppError, tag: String, onRetry: () -> Unit) {
    Column(Modifier.testTag("$tag-failed"), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        BodyText(stringResource(R.string.this_did_not_load))
        QuietText(error.description())
        TextButton(
            onClick = onRetry,
            modifier = Modifier.heightIn(min = 48.dp).testTag("$tag-retry"),
            contentPadding = PaddingValues(0.dp),
        ) {
            Text(stringResource(R.string.error_try_again), color = KhepriTheme.colors.signal)
        }
    }
}

/**
 * What is missing before a block says anything, in the server's words: the needs, then the sentence. A need the
 * sentence already spells out is not said twice.
 */
@Composable
internal fun MissingData(needs: List<StatsNeed>, read: String, modifier: Modifier = Modifier) {
    val lines = needs.map { it.text }.filter { it !in read } + listOf(read).filter { it.isNotBlank() }
    Column(
        modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
    ) {
        lines.forEachIndexed { index, line -> BodyText(line, quiet = index > 0) }
    }
}

@Composable
internal fun BodyText(text: String, modifier: Modifier = Modifier, quiet: Boolean = false) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = if (quiet) KhepriTheme.colors.mutedForeground else KhepriTheme.colors.foreground,
    )
}

@Composable
internal fun QuietText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = KhepriTheme.colors.mutedForeground,
    )
}
