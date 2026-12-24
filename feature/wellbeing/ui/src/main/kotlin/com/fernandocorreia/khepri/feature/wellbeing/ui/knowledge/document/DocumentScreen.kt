package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.PageFrame
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.StalenessLine
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlockText
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownCodePart
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentStatus
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText
import com.fernandocorreia.khepri.feature.wellbeing.ui.R as WellbeingR
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.previewLibrary
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.previewNow
import kotlinx.coroutines.launch

@Composable
fun DocumentScreen(viewModel: DocumentViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DocumentContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun DocumentContent(
    state: DocumentUiState,
    onEvent: (DocumentEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.testTag("document"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = { SectionTopBar(state.title, { onEvent(DocumentEvent.Back) }) },
    ) { padding ->
        PageFrame(state.page, { onEvent(DocumentEvent.Refresh) }, "document", Modifier.padding(padding)) {
            Readable(it, state, onEvent)
        }
    }
}

/** What stands over the text, one row each. */
internal enum class Lead {
    Stale,
    Header,
    ReadAgain,
    Error,
    Contents,
    NoText,
}

/** The text's first piece comes after these, so a heading's row is its place among the pieces and their number. */
internal fun DocumentUiState.leads(readable: ReadableDocument): List<Lead> = buildList {
    if (page.stale != null) add(Lead.Stale)
    add(Lead.Header)
    if (readable.document.status == DocumentStatus.Failed) add(Lead.ReadAgain)
    if (error != null) add(Lead.Error)
    if (readable.contents.isNotEmpty()) add(Lead.Contents)
    if (readable.pieces.isEmpty()) add(Lead.NoText)
}

@Composable
private fun Readable(readable: ReadableDocument, state: DocumentUiState, onEvent: (DocumentEvent) -> Unit) {
    val rows = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val still = LocalReduceMotion.current
    val leads = state.leads(readable)
    // Parts of one code block have the same longest line, and scroll sideways as one.
    val sideways = remember(readable) { mutableMapOf<String, ScrollState>() }
    val jump = { piece: Int ->
        scope.launch {
            val row = leads.size + piece
            if (still) rows.scrollToItem(row) else rows.animateScrollToItem(row)
        }
        Unit
    }
    LazyColumn(
        Modifier.fillMaxSize().testTag("document-text"),
        state = rows,
        contentPadding = PaddingValues(KhepriTheme.spacing.xl),
    ) {
        leads.forEach { lead ->
            item(key = lead) {
                Box(Modifier.padding(bottom = if (lead == leads.last()) 0.dp else KhepriTheme.spacing.md)) {
                    when (lead) {
                        Lead.Stale -> state.page.stale?.let { StalenessLine(it) }
                        Lead.Header -> DocumentHeader(readable.document, state.now)
                        Lead.ReadAgain -> ReadAgain(state.queued) { onEvent(DocumentEvent.ReadAgain) }
                        Lead.Error -> state.error?.let { ErrorLine(it, "document-error") }
                        Lead.Contents -> DocumentContents(readable.contents, onSelect = { jump(it.index) })
                        Lead.NoText -> NoText(readable.document.status)
                    }
                }
            }
        }
        itemsIndexed(readable.pieces) { index, piece ->
            val gap = if (piece.continues) 0.dp else KhepriTheme.spacing.md
            SelectionContainer(Modifier.padding(top = gap).testTag("block-$index")) {
                Piece(piece) { widest -> sideways.getOrPut(widest) { ScrollState(0) } }
            }
        }
    }
}

@Composable
private fun Piece(piece: TextPiece, scroll: (widest: String) -> ScrollState) {
    val block = piece.block
    val widest = piece.widest
    if (block is MarkdownBlock.Code && widest != null) {
        MarkdownCodePart(block.text, scroll(widest), widest, first = !piece.continues, last = !piece.goesOn)
    } else MarkdownBlockText(block)
}

@Composable
private fun ReadAgain(queued: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = !queued, modifier = Modifier.testTag("document-read-again")) {
        Icon(painterResource(WellbeingR.drawable.ic_refresh), contentDescription = null, Modifier.size(18.dp))
        Text(
            stringResource(if (queued) R.string.queued_to_read_again else R.string.read_again_2),
            Modifier.padding(start = KhepriTheme.spacing.sm),
        )
    }
}

@Composable
private fun NoText(status: DocumentStatus) {
    Text(
        stringResource(
            if (status == DocumentStatus.Pending) R.string.still_being_read_the_text_appears_here
            else R.string.there_is_no_text_in_this_document
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.mutedForeground,
        modifier = Modifier.testTag("document-no-text"),
    )
}

@Preview
@Composable
private fun DocumentPreview() {
    KhepriTheme { DocumentContent(DocumentUiState("Plan", previewPage, now = previewNow), onEvent = {}) }
}

/** Every kind of block, two-digit numbers and a line of code wider than the page among them. */
internal val previewReadable =
    previewLibrary.documents.first().let { document ->
        val text =
            """
            # Knee plan

            Six weeks, **three sessions** a week. Stop at the first _sharp_ pain.

            ## Weeks 1–4

            - Slow squats to a box, three sets of eight
            - `5 min` on the bike first

            > Pain that is gone by the morning is fine.

            ### Strength

            1. Split squat
            10. Hamstring curl, both sides, one after the other without resting

            ```
            Mon  squat 3x8 @ 40 kg   rest 2:00   curl 3x12 @ 15 kg   rest 1:30
              Wed  bike 30:00
            ```

            ---

            ## Weeks 5 and 6

            Add the stairs.
            """
                .trimIndent()
        ReadableDocument(document, DocumentText(document, text).pieces())
    }

internal val previewPage = PageState(Loadable.Content(previewReadable))
