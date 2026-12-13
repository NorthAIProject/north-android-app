package com.fernandocorreia.khepri.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The coach's replies as iOS's inline Markdown shows them. */
@RunWith(AndroidJUnit4::class)
class InlineMarkdownTest {
    private fun render(text: String) = inlineMarkdown(text, link = Color.Blue)

    private fun AnnotatedString.styled(predicate: (androidx.compose.ui.text.SpanStyle) -> Boolean): List<String> =
        spanStyles.filter { predicate(it.item) }.map { this.text.substring(it.start, it.end) }

    @Test
    fun `emphasis, strong, strikethrough and code lose their marks`() {
        val shown = render("Keep it *slow*, **brace** first, ~~bounce~~ and `RPE 7`.")
        assertEquals("Keep it slow, brace first, bounce and RPE 7.", shown.text)
        assertEquals(listOf("slow"), shown.styled { it.fontStyle == FontStyle.Italic })
        assertEquals(listOf("brace"), shown.styled { it.fontWeight == FontWeight.Bold })
        assertEquals(listOf("bounce"), shown.styled { it.textDecoration == TextDecoration.LineThrough })
        assertEquals(listOf("RPE 7"), shown.styled { it.fontFamily == FontFamily.Monospace })
    }

    @Test
    fun `emphasis nests and underscores work at word edges only`() {
        val shown = render("**Go _hard_ today** but snake_case_name stays")
        assertEquals("Go hard today but snake_case_name stays", shown.text)
        assertEquals(listOf("hard"), shown.styled { it.fontStyle == FontStyle.Italic })
    }

    @Test
    fun `a link keeps its words and opens its address`() {
        val shown = render("See [the guide](https://kheprios.com/guide).")
        assertEquals("See the guide.", shown.text)
        val link = shown.getLinkAnnotations(0, shown.length).single()
        assertEquals("https://kheprios.com/guide", (link.item as LinkAnnotation.Url).url)
        assertEquals("the guide", shown.text.substring(link.start, link.end))
    }

    @Test
    fun `line breaks and block syntax stay as typed`() {
        val text = "# Plan\n\n- Squat 5x5\n> rest 2 min\n  indented"
        assertEquals(text, render(text).text)
    }

    @Test
    fun `a mark that never closes or that a space follows is plain text`() {
        assertEquals("**bold and `code and [link](", render("**bold and `code and [link](").text)
        assertEquals("2 * 3 * 4", render("2 * 3 * 4").text)
        assertTrue(render("2 * 3 * 4").spanStyles.isEmpty())
        assertEquals("a [label](not a url)", render("a [label](not a url)").text)
    }

    @Test
    fun `an escaped mark is the character`() {
        assertEquals("5 *sets*", render("5 \\*sets\\*").text)
    }
}
