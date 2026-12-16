package com.fernandocorreia.khepri.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle

/**
 * The coach's Markdown as iOS renders it (`AttributedString(markdown:)` with `inlineOnlyPreservingWhitespace`):
 * emphasis, strong, strikethrough, code and links, with every line break kept. Block syntax (`#`, `-`, `>`) stays as
 * typed, and a delimiter that never closes, or that a space follows, is plain text: nothing is ever lost.
 */
public fun inlineMarkdown(text: String, link: Color, code: Color = Color.Unspecified): AnnotatedString =
    buildAnnotatedString {
        InlineParser(text, link, code).appendRange(this, 0, text.length)
    }

private class InlineParser(private val text: String, private val link: Color, private val code: Color) {
    fun appendRange(out: AnnotatedString.Builder, from: Int, to: Int) {
        var at = from
        while (at < to) {
            at = appendAt(out, at, to)
        }
    }

    /** Appends what starts at [at] and returns where the next piece starts. */
    private fun appendAt(out: AnnotatedString.Builder, at: Int, to: Int): Int {
        val char = text[at]
        return when {
            char == '\\' && at + 1 < to && text[at + 1] in ESCAPABLE -> {
                out.append(text[at + 1])
                at + 2
            }
            char == '`' -> codeSpan(out, at, to)
            char == '[' -> linkAt(out, at, to)
            text.startsWith("**", at) || text.startsWith("__", at) ->
                span(out, at, to, text.substring(at, at + 2), SpanStyle(fontWeight = FontWeight.Bold))
            text.startsWith("~~", at) -> span(out, at, to, "~~", SpanStyle(textDecoration = TextDecoration.LineThrough))
            char == '*' || char == '_' -> span(out, at, to, char.toString(), SpanStyle(fontStyle = FontStyle.Italic))
            else -> {
                out.append(char)
                at + 1
            }
        }
    }

    private fun codeSpan(out: AnnotatedString.Builder, at: Int, to: Int): Int {
        val close = text.indexOf('`', at + 1).takeIf { it in (at + 2)..<to } ?: return literal(out, at)
        out.withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = code)) {
            append(text, at + 1, close)
        }
        return close + 1
    }

    private fun linkAt(out: AnnotatedString.Builder, at: Int, to: Int): Int {
        val (labelEnd, urlEnd) = linkBounds(at, to) ?: return literal(out, at)
        val url = text.substring(labelEnd + 2, urlEnd)
        out.withLink(
            LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(color = link, textDecoration = TextDecoration.Underline)))
        ) {
            appendRange(this, at + 1, labelEnd)
        }
        return urlEnd + 1
    }

    /**
     * Where `[label](url)` at [at] ends its label and its address, if it is one: words, then an address without spaces.
     */
    private fun linkBounds(at: Int, to: Int): Pair<Int, Int>? {
        val labelEnd = text.indexOf("](", at + 1).takeIf { it in (at + 2)..<to }
        val urlEnd = labelEnd?.let { text.indexOf(')', it + 2).takeIf { end -> end in (it + 3)..<to } }
        val spaced = labelEnd != null && urlEnd != null && text.substring(labelEnd + 2, urlEnd).any(Char::isWhitespace)
        return if (labelEnd == null || urlEnd == null || spaced) null else labelEnd to urlEnd
    }

    /** [delimiter] opens before a non-space and closes after one; `_` never works inside a word. */
    private fun span(out: AnnotatedString.Builder, at: Int, to: Int, delimiter: String, style: SpanStyle): Int {
        val inner = at + delimiter.length
        val close = if (opens(at, inner, to, delimiter)) closing(inner, to, delimiter) else null
        close ?: return literal(out, at, delimiter.length)
        out.withStyle(style) { appendRange(this, inner, close) }
        return close + delimiter.length
    }

    private fun closing(inner: Int, to: Int, delimiter: String): Int? {
        var close = text.indexOf(delimiter, inner + 1)
        while (close in (inner + 1)..<to && !closes(close, delimiter)) close = text.indexOf(delimiter, close + 1)
        return close.takeIf { it in (inner + 1)..<to }
    }

    private fun opens(at: Int, inner: Int, to: Int, delimiter: String): Boolean {
        if (inner >= to || text[inner].isWhitespace()) return false
        return delimiter[0] != '_' || at == 0 || !text[at - 1].isLetterOrDigit()
    }

    private fun closes(close: Int, delimiter: String): Boolean {
        if (text[close - 1].isWhitespace()) return false
        val after = close + delimiter.length
        return delimiter[0] != '_' || after >= text.length || !text[after].isLetterOrDigit()
    }

    private fun literal(out: AnnotatedString.Builder, at: Int, length: Int = 1): Int {
        out.append(text, at, at + length)
        return at + length
    }

    companion object {
        const val ESCAPABLE = "\\`*_~[]()#!-+.>"
    }
}
