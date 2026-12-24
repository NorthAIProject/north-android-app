package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.Waiting
import com.fernandocorreia.khepri.core.ui.groupedShape
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.HitRun
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.SearchHit

/** The passages a search found, as the coach would find them. */
internal fun LazyListScope.searchResults(search: LibrarySearch, onEvent: (KnowledgeEvent) -> Unit) {
    item(key = "matches") {
        Eyebrow(
            stringResource(R.string.matches),
            Modifier.padding(start = KhepriTheme.spacing.lg, bottom = KhepriTheme.spacing.sm).semantics { heading() },
        )
    }
    search.error?.let {
        item(key = "search-error") {
            ErrorLine(it, "knowledge-search-error", onRetry = { onEvent(KnowledgeEvent.SearchAgain) })
        }
    }
    val found = search.found
    when {
        found == null -> if (search.error == null) item(key = "searching") { Waiting("knowledge-searching") }
        found.isEmpty() -> item(key = "no-matches") { NoMatches() }
        else ->
            itemsIndexed(found) { index, hit ->
                HitRow(
                    hit,
                    onClick = { onEvent(KnowledgeEvent.Open(hit.documentId, hit.title)) },
                    modifier = Modifier.clip(groupedShape(index, found.lastIndex)).testTag("hit-$index"),
                )
            }
    }
}

@Composable
private fun NoMatches() {
    Text(
        stringResource(R.string.nothing_matches_yet),
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.mutedForeground,
        modifier =
            Modifier.padding(horizontal = KhepriTheme.spacing.lg)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("knowledge-no-matches"),
    )
}

@Composable
private fun HitRow(hit: SearchHit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GroupedRow(modifier, onClick = onClick) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            Text(
                (listOf(hit.title) + hit.path).joinToString(" › "),
                style = MaterialTheme.typography.labelMedium,
                color = KhepriTheme.colors.signal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                highlighted(hit.runs, KhepriTheme.colors.signal),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** What the search matched, in bold and [color]. */
internal fun highlighted(runs: List<HitRun>, color: Color): AnnotatedString = buildAnnotatedString {
    runs.forEach { run ->
        if (run.matched) withStyle(SpanStyle(color, fontWeight = FontWeight.Bold)) { append(run.text) }
        else append(run.text)
    }
}

@Preview
@Composable
private fun HitRowPreview() {
    KhepriTheme { HitRow(previewHits.first(), onClick = {}) }
}
