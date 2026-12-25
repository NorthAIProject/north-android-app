package com.fernandocorreia.khepri.core.ui.markdown

import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock.Bullet
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock.Paragraph
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownDocument.Section
import org.junit.Assert.assertEquals
import org.junit.Test

/** iOS `MarkdownDocumentTests`. */
class MarkdownDocumentTest {
    @Test
    fun `the opening leads and each heading starts a section`() {
        assertEquals(
            MarkdownDocument(
                lead = listOf(Paragraph("Abertura.")),
                sections =
                    listOf(
                        Section("O que avançou", listOf(Bullet("Agachamento"), Paragraph("Bem."))),
                        Section("Próxima semana", emptyList()),
                    ),
            ),
            markdownDocument("# Semana\n\nAbertura.\n\n## O que avançou\n\n- Agachamento\n\nBem.\n\n## Próxima semana"),
        )
    }

    @Test
    fun `a briefing without headings is all opening`() {
        assertEquals(
            MarkdownDocument(listOf(Paragraph("Recovery is low."), Paragraph("Last was yesterday.")), emptyList()),
            markdownDocument("Recovery is low.\n\nLast was yesterday."),
        )
    }

    @Test
    fun `only a title at the top is dropped`() {
        assertEquals(
            MarkdownDocument(listOf(Paragraph("Opening.")), listOf(Section("Later", emptyList()))),
            markdownDocument("Opening.\n\n# Later"),
        )
        assertEquals(MarkdownDocument(emptyList(), emptyList()), markdownDocument(""))
    }
}
