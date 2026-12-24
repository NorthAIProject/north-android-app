package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageFrame
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SearchField
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.StalenessLine
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.core.ui.groupedShape
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryCounts
import com.fernandocorreia.khepri.feature.wellbeing.ui.R as WellbeingR

/**
 * What the picker offers: what the server reads (PDF, Markdown, CSV and other plain text). Many phones do not know
 * `.md` and call it `application/octet-stream`; the server refuses what is not text, and says so.
 */
private val DOCUMENT_TYPES = arrayOf("application/pdf", "text/*", "application/octet-stream")

@Composable
fun KnowledgeScreen(viewModel: KnowledgeViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.onEvent(KnowledgeEvent.Shown) }
    val files =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            uri?.let { viewModel.onEvent(KnowledgeEvent.Picked(it.toString())) }
        }
    KnowledgeContent(state, viewModel::onEvent, onAddFile = { files.launch(DOCUMENT_TYPES) }, modifier)
}

@Composable
internal fun KnowledgeContent(
    state: KnowledgeUiState,
    onEvent: (KnowledgeEvent) -> Unit,
    onAddFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.testTag("knowledge"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = {
            SectionTopBar(
                stringResource(R.string.knowledge),
                { onEvent(KnowledgeEvent.Back) },
                actions = { KnowledgeMenu(state.queued, state.uploading, onEvent, onAddFile) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            if (state.canSearch) {
                SearchField(
                    state.search.query,
                    stringResource(R.string.search_your_library),
                    { onEvent(KnowledgeEvent.Search(it)) },
                    "knowledge-search",
                )
            }
            if (state.uploading) Uploading()
            state.problem?.let { Problem(it) }
            PageFrame(state.page, { onEvent(KnowledgeEvent.Refresh) }, "knowledge") { library ->
                if (library.documents.isEmpty() && !state.search.isOn) {
                    EmptyLibrary(!state.uploading, { onEvent(KnowledgeEvent.WriteNote) }, onAddFile)
                } else {
                    Shelf(library, state, onEvent)
                }
            }
        }
    }
}

@Composable
private fun Uploading() {
    Row(
        Modifier.padding(horizontal = KhepriTheme.spacing.xl, vertical = KhepriTheme.spacing.sm)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .testTag("knowledge-uploading"),
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(16.dp), color = KhepriTheme.colors.signal, strokeWidth = 2.dp)
        Text(stringResource(R.string.uploading), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Problem(problem: KnowledgeProblem) {
    Text(
        when (problem) {
            KnowledgeProblem.Unreadable -> stringResource(R.string.that_file_couldnt_be_read)
            KnowledgeProblem.TooLarge -> stringResource(R.string.that_file_is_larger_than_8_mb)
            is KnowledgeProblem.Refused -> problem.error.description()
        },
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.destructive,
        modifier =
            Modifier.padding(horizontal = KhepriTheme.spacing.xl, vertical = KhepriTheme.spacing.sm)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("knowledge-error"),
    )
}

/** The library's documents, or what a search found in them. */
@Composable
private fun Shelf(library: Library, state: KnowledgeUiState, onEvent: (KnowledgeEvent) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().testTag("knowledge-list"),
        contentPadding =
            PaddingValues(
                start = KhepriTheme.spacing.lg,
                top = KhepriTheme.spacing.lg,
                end = KhepriTheme.spacing.lg,
                bottom = KhepriTheme.spacing.xxl,
            ),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        state.page.stale?.let { item(key = "stale") { StalenessLine(it) } }
        if (state.search.isOn) searchResults(state.search, onEvent) else documents(library, state, onEvent)
    }
}

private fun LazyListScope.documents(library: Library, state: KnowledgeUiState, onEvent: (KnowledgeEvent) -> Unit) {
    itemsIndexed(library.documents, key = { _, document -> "document-${document.id}" }) { index, document ->
        DocumentRow(
            document,
            state.now,
            enabled = document.id !in state.removing,
            onOpen = { onEvent(KnowledgeEvent.Open(document.id, document.title)) },
            onDelete = { onEvent(KnowledgeEvent.Delete(document.id)) },
            modifier = Modifier.animateItem().clip(groupedShape(index, library.documents.lastIndex)),
        )
    }
    item(key = "counts") {
        Text(
            countsLine(library.counts),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
            modifier =
                Modifier.padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm)
                    .testTag("knowledge-counts"),
        )
    }
}

/** "3 ready, 1 being read, 1 could not be read", leaving out the zeros after the first. */
@Composable
private fun countsLine(counts: LibraryCounts): String {
    val pending = counts.pending.takeIf { it > 0 }?.let { stringResource(R.string.x_being_read, it) }
    val failed = counts.failed.takeIf { it > 0 }?.let { stringResource(R.string.x_could_not_be_read, it) }
    return listOfNotNull(stringResource(R.string.x_ready, counts.ready), pending, failed).joinToString()
}

/** Scrolls, so an empty library can still be pulled to refresh. */
@Composable
private fun EmptyLibrary(canAdd: Boolean, onWrite: () -> Unit, onAddFile: () -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(KhepriTheme.spacing.xxl)
            .testTag("knowledge-empty"),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(WellbeingR.drawable.ic_library),
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = KhepriTheme.colors.mutedForeground,
        )
        Text(
            stringResource(R.string.your_library_is_empty),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.add_notes_and_documents_your_coach),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
        ProminentButton(stringResource(R.string.write_a_note), onWrite, Modifier.testTag("empty-write-note"))
        OutlinedButton(onClick = onAddFile, enabled = canAdd, modifier = Modifier.testTag("empty-add-file")) {
            Text(stringResource(R.string.add_a_file))
        }
    }
}

@Preview
@Composable
private fun KnowledgePreview() {
    KhepriTheme {
        KnowledgeContent(KnowledgeUiState(PageState(Loadable.Content(previewLibrary)), now = previewNow), {}, {})
    }
}
