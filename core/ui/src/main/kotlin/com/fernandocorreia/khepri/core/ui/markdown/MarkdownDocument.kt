package com.fernandocorreia.khepri.core.ui.markdown

/**
 * A report split the way it is read (iOS `MarkdownDocument`): the opening the coach leads with, then one section per
 * heading. It goes by position, never by a heading's words, which are in the reader's language.
 */
public data class MarkdownDocument(val lead: List<MarkdownBlock>, val sections: List<Section>) {
    public data class Section(val heading: String, val blocks: List<MarkdownBlock>)
}

/** [text] split into its opening and sections. A level-1 heading at the top is the title, which the screen shows. */
public fun markdownDocument(text: String): MarkdownDocument {
    val blocks =
        parseMarkdown(text).let { all ->
            if ((all.firstOrNull() as? MarkdownBlock.Heading)?.level == 1) all.drop(1) else all
        }
    val headings = blocks.outline().map { it.index }
    return MarkdownDocument(
        lead = blocks.take(headings.firstOrNull() ?: blocks.size),
        sections =
            headings.mapIndexed { place, at ->
                val end = headings.getOrElse(place + 1) { blocks.size }
                MarkdownDocument.Section((blocks[at] as MarkdownBlock.Heading).text, blocks.subList(at + 1, end))
            },
    )
}
