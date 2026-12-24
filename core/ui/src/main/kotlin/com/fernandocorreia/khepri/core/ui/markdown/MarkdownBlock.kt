package com.fernandocorreia.khepri.core.ui.markdown

/**
 * One block of a Markdown document: the few forms the coach writes in a report, and the fences, quotes and rules people
 * put in their own notes. The text of each is inline Markdown, except [Code].
 */
public sealed interface MarkdownBlock {
    public data class Heading(val level: Int, val text: String) : MarkdownBlock

    public data class Bullet(val text: String) : MarkdownBlock

    public data class Numbered(val number: String, val text: String) : MarkdownBlock

    public data class Paragraph(val text: String) : MarkdownBlock

    /** A fenced block, kept exactly as written. */
    public data class Code(val text: String) : MarkdownBlock

    public data class Quote(val text: String) : MarkdownBlock

    public data object Rule : MarkdownBlock
}

/** A heading and its place among the blocks, for a contents list that jumps to it. */
public data class MarkdownHeading(val index: Int, val level: Int, val text: String)

public fun List<MarkdownBlock>.outline(): List<MarkdownHeading> = mapIndexedNotNull { index, block ->
    (block as? MarkdownBlock.Heading)?.let { MarkdownHeading(index, it.level, it.text) }
}

/**
 * [text] as blocks (iOS `MarkdownBlock.parse`). Lines of a paragraph are joined, so the hard-wrapped text of a PDF
 * flows; whatever is no known block is a paragraph, so nothing is dropped.
 */
public fun parseMarkdown(text: String): List<MarkdownBlock> = MarkdownParser().parse(text)

private class MarkdownParser {
    private val blocks = mutableListOf<MarkdownBlock>()
    private val paragraph = mutableListOf<String>()
    private val quote = mutableListOf<String>()
    private var fence: MutableList<String>? = null

    fun parse(text: String): List<MarkdownBlock> {
        text.lineSequence().forEach { raw -> fence?.let { fenced(it, raw) } ?: open(raw.trim()) }
        flush()
        closeFence()
        return blocks
    }

    private fun fenced(code: MutableList<String>, raw: String) {
        if (isFence(raw.trim())) closeFence() else code += raw
    }

    private fun open(line: String) {
        val block = lineBlock(line)
        when {
            line.isEmpty() -> flush()
            isFence(line) -> {
                flush()
                fence = mutableListOf()
            }
            line.startsWith(">") -> {
                if (paragraph.isNotEmpty()) flush()
                quote += line.drop(1).trim()
            }
            block != null -> {
                flush()
                blocks += block
            }
            else -> {
                if (quote.isNotEmpty()) flush()
                paragraph += line
            }
        }
    }

    private fun flush() {
        if (paragraph.isNotEmpty()) blocks += MarkdownBlock.Paragraph(paragraph.joinToString(" "))
        if (quote.isNotEmpty()) blocks += MarkdownBlock.Quote(quote.joinToString(" "))
        paragraph.clear()
        quote.clear()
    }

    private fun closeFence() {
        fence?.let { blocks += MarkdownBlock.Code(it.joinToString("\n")) }
        fence = null
    }
}

private fun isFence(line: String) = line.startsWith("```") || line.startsWith("~~~")

/** The blocks that are whole on one line. The rule comes first, since `* * *` would otherwise be a bullet. */
private fun lineBlock(line: String): MarkdownBlock? {
    if (isRule(line)) return MarkdownBlock.Rule
    val heading = HEADING.matchEntire(line)?.destructured
    val numbered = NUMBERED.matchEntire(line)?.destructured
    return when {
        heading != null -> heading.let { (hashes, text) -> MarkdownBlock.Heading(hashes.length, text.trim()) }
        line.startsWith("- ") || line.startsWith("* ") -> MarkdownBlock.Bullet(line.drop(2))
        numbered != null -> numbered.let { (number, text) -> MarkdownBlock.Numbered(number, text) }
        else -> null
    }
}

/** `---`, `***` or `___`, spaced or not. */
private fun isRule(line: String): Boolean {
    val marks = line.filter { it != ' ' }
    return marks.length >= RULE_LENGTH && marks[0] in "-*_" && marks.all { it == marks[0] }
}

private val HEADING = Regex("(#{1,6}) (.*)")
private val NUMBERED = Regex("(\\d+)\\. (.*)")
private const val RULE_LENGTH = 3
