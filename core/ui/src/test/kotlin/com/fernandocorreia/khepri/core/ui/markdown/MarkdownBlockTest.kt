package com.fernandocorreia.khepri.core.ui.markdown

import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock.Bullet
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock.Code
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock.Heading
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock.Numbered
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock.Paragraph
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock.Quote
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock.Rule
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** iOS `MarkdownBlockTests`, then what only Android pins. */
class MarkdownBlockTest {
    @Test
    fun `reads the blocks a coach's report uses`() {
        val report =
            """
            ## The week

            Four sessions, sleep steady
            at 7.2 h.

            - Two long runs
            * One **strength** day
            1. Keep the Monday run
            12. Add a rest day
            #not a heading
            """
                .trimIndent()
        val blocks =
            listOf(
                Heading(2, "The week"),
                Paragraph("Four sessions, sleep steady at 7.2 h."),
                Bullet("Two long runs"),
                Bullet("One **strength** day"),
                Numbered("1", "Keep the Monday run"),
                Numbered("12", "Add a rest day"),
                Paragraph("#not a heading"),
            )
        assertEquals(blocks, parseMarkdown(report))
    }

    @Test
    fun `keeps a fenced block as it was written`() {
        val blocks = parseMarkdown("Warm-up:\n\n```\n# not a heading\n  - not a bullet\n```\nAfter.")
        assertEquals(
            listOf(Paragraph("Warm-up:"), Code("# not a heading\n  - not a bullet"), Paragraph("After.")),
            blocks,
        )
    }

    @Test
    fun `a fence that never closes runs to the end`() {
        assertEquals(listOf(Code("squat 5x5")), parseMarkdown("~~~\nsquat 5x5"))
    }

    @Test
    fun `joins quoted lines into one quote`() {
        val blocks = parseMarkdown("> Keep the knee\n> over the toe.\n\n>Second")
        assertEquals(listOf(Quote("Keep the knee over the toe."), Quote("Second")), blocks)
    }

    @Test
    fun `reads rules, spaced or not`() {
        assertEquals(
            listOf(Paragraph("One"), Rule, Rule, Paragraph("Two")),
            parseMarkdown("One\n\n---\n\n* * *\n\nTwo"),
        )
    }

    @Test
    fun `joins the hard-wrapped lines of a PDF`() {
        val blocks = parseMarkdown("Phase one runs for\nsix weeks, three\nsessions a week.\n\nPhase two")
        assertEquals(
            listOf(Paragraph("Phase one runs for six weeks, three sessions a week."), Paragraph("Phase two")),
            blocks,
        )
    }

    @Test
    fun `outlines the headings by their place`() {
        val blocks = parseMarkdown("# Plan\n\nIntro\n\n## Weeks 1–4\n\n- Base\n\n### Long run")
        val outline =
            listOf(
                MarkdownHeading(0, 1, "Plan"),
                MarkdownHeading(2, 2, "Weeks 1–4"),
                MarkdownHeading(4, 3, "Long run"),
            )
        assertEquals(outline, blocks.outline())
    }

    @Test
    fun `a file written on Windows reads the same, and nothing is no blocks`() {
        assertEquals(listOf(Paragraph("One two"), Bullet("Three")), parseMarkdown("One\r\ntwo\r\n- Three\r\n"))
        assertEquals(emptyList<MarkdownBlock>(), parseMarkdown(" \n\n"))
    }

    @Test
    fun `what only looks like a block is a paragraph`() {
        listOf("####### Seven", "##", "7.2 h of sleep", "-5 degrees", "--", "1.").forEach {
            assertEquals(listOf(Paragraph(it)), parseMarkdown(it))
        }
    }
}
