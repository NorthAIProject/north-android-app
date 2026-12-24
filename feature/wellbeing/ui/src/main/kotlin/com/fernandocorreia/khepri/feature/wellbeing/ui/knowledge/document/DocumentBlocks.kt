package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document

import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock
import com.fernandocorreia.khepri.core.ui.markdown.parseMarkdown
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentKind
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText

/**
 * A block, or a part of one too long to lay out at once. [continues] the part above it, and [goesOn] in the one below:
 * the parts are drawn as one block. [widest] is the longest line of a code block in parts, which all scroll as far.
 */
data class TextPiece(
    val block: MarkdownBlock,
    val continues: Boolean = false,
    val goesOn: Boolean = false,
    val widest: String? = null,
)

/**
 * The text in pieces short enough to lay out one at a time: a file of 8 MB may hold no blank line at all. A CSV is no
 * Markdown, so its rows stay rows.
 */
internal fun DocumentText.pieces(): List<TextPiece> {
    val blocks =
        when {
            text.isBlank() -> emptyList()
            document.kind == DocumentKind.Csv -> listOf(MarkdownBlock.Code(text.trim()))
            else -> parseMarkdown(text)
        }
    return blocks.flatMap { it.inPieces() }
}

private fun MarkdownBlock.inPieces(): List<TextPiece> =
    when (this) {
        is MarkdownBlock.Paragraph -> text.cut(PROSE).joined(MarkdownBlock::Paragraph)
        is MarkdownBlock.Quote -> text.cut(PROSE).joined(MarkdownBlock::Quote)
        is MarkdownBlock.Code -> text.cut(LINES).joined(MarkdownBlock::Code, widest = text.longestLine())
        else -> listOf(TextPiece(this))
    }

private fun List<String>.joined(block: (String) -> MarkdownBlock, widest: String? = null): List<TextPiece> =
    mapIndexed { index, text ->
        TextPiece(block(text), continues = index > 0, goesOn = index < lastIndex, widest.takeIf { size > 1 })
    }

private fun String.longestLine(): String = lineSequence().maxBy { it.length }.take(LONGEST)

/**
 * Cut after the last of [ends] that keeps a piece within [LONGEST], the first kind that there is, or right there when
 * there is none. The last character of an end is a space or a line break, and goes.
 */
private fun String.cut(ends: List<String>): List<String> {
    if (length <= LONGEST) return listOf(this)
    val pieces = mutableListOf<String>()
    var from = 0
    while (length - from > LONGEST) {
        val next = ends.firstNotNullOfOrNull { endAfter(it, from) }
        pieces += substring(from, next?.minus(1) ?: (from + LONGEST))
        from = next ?: (from + LONGEST)
    }
    return pieces + substring(from)
}

/** Where the text goes on after the last [end] of the piece that begins at [from]. */
private fun String.endAfter(end: String, from: Int): Int? =
    lastIndexOf(end, from + LONGEST + 1 - end.length).takeIf { it > from }?.plus(end.length)

private val PROSE = listOf(". ", " ")
private val LINES = listOf("\n")

internal const val LONGEST = 2_000
