package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document

import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock
import com.fernandocorreia.khepri.core.ui.markdown.parseMarkdown
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentKind
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText

/**
 * The text as blocks short enough to lay out one at a time: a file of 8 MB may hold no blank line at all. A CSV is no
 * Markdown, so its rows stay rows.
 */
internal fun DocumentText.blocks(): List<MarkdownBlock> {
    val blocks =
        when {
            text.isBlank() -> emptyList()
            document.kind == DocumentKind.Csv -> listOf(MarkdownBlock.Code(text.trim()))
            else -> parseMarkdown(text)
        }
    return blocks.flatMap { it.inPieces() }
}

private fun MarkdownBlock.inPieces(): List<MarkdownBlock> =
    when (this) {
        is MarkdownBlock.Paragraph -> text.pieces(' ').map(MarkdownBlock::Paragraph)
        is MarkdownBlock.Quote -> text.pieces(' ').map(MarkdownBlock::Quote)
        is MarkdownBlock.Code -> text.pieces('\n').map(MarkdownBlock::Code)
        else -> listOf(this)
    }

/** Cut at the last [end] that keeps a piece within [LONGEST], or there when it has none. */
private fun String.pieces(end: Char): List<String> {
    if (length <= LONGEST) return listOf(this)
    val pieces = mutableListOf<String>()
    var from = 0
    while (length - from > LONGEST) {
        val cut = lastIndexOf(end, from + LONGEST).takeIf { it > from }
        pieces += substring(from, cut ?: (from + LONGEST))
        from = cut?.plus(1) ?: (from + LONGEST)
    }
    return pieces + substring(from)
}

internal const val LONGEST = 2_000
