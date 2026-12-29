package com.fernandocorreia.khepri.core.ui.markdown

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.GeistMonoFamily
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.inlineMarkdown

/**
 * One [block], drawn as iOS `MarkdownBlocksView` draws it. The caller stacks them, in a lazy list when there are many.
 */
@Composable
public fun MarkdownBlockText(block: MarkdownBlock, modifier: Modifier = Modifier) {
    when (block) {
        is MarkdownBlock.Heading ->
            Prose(
                block.text,
                modifier.padding(top = KhepriTheme.spacing.xs).semantics { heading() },
                if (block.level <= 2) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                FontWeight.SemiBold,
            )
        is MarkdownBlock.Bullet -> Item(block.text, modifier) { Dot() }
        is MarkdownBlock.Numbered -> Item(block.text, modifier) { Number(block.number) }
        is MarkdownBlock.Paragraph -> Prose(block.text, modifier)
        is MarkdownBlock.Code -> Code(block.text, modifier)
        is MarkdownBlock.Quote -> Quote(block.text, modifier)
        MarkdownBlock.Rule ->
            HorizontalDivider(modifier.padding(vertical = KhepriTheme.spacing.xs), color = KhepriTheme.colors.border)
    }
}

@Composable
private fun Prose(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    weight: FontWeight? = null,
    color: Color = Color.Unspecified,
) {
    val link = KhepriTheme.colors.signal
    val code = KhepriTheme.colors.muted
    Text(
        remember(text, link, code) { inlineMarkdown(text, link, code) },
        style = style,
        fontWeight = weight,
        color = color,
        modifier = modifier,
    )
}

/** A list item after its [mark], which sits on the first line's middle. */
@Composable
private fun Item(text: String, modifier: Modifier = Modifier, mark: @Composable () -> Unit) {
    val line = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.height(line), contentAlignment = Alignment.Center) { mark() }
        Prose(text, Modifier.weight(1f))
    }
}

@Composable
private fun Dot() {
    Box(Modifier.size(6.dp).background(KhepriTheme.colors.signal, CircleShape))
}

@Composable
private fun Number(number: String) {
    val signal = KhepriTheme.colors.signal
    Text(
        number,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = GeistMonoFamily),
        color = KhepriTheme.colors.signalText,
        modifier =
            Modifier.background(signal.copy(alpha = TINT), CircleShape).padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/**
 * One part of a code block too long to lay out at once. Stacked without a gap from [first] to [last], the parts look
 * and, sharing [scroll], move as one: each is as wide as [widest], the longest line of them all.
 */
@Composable
public fun MarkdownCodePart(
    text: String,
    scroll: ScrollState,
    widest: String,
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
) {
    val style = codeStyle()
    val measurer = rememberTextMeasurer()
    val width = remember(widest, style, measurer) { measurer.measure(widest, style, softWrap = false).size.width }
    CodeBox(scroll, first, last, modifier) {
        Text(text, Modifier.width(with(LocalDensity.current) { width.toDp() }), style = style, softWrap = false)
    }
}

/** Exactly as written: a long line scrolls sideways instead of wrapping. */
@Composable
private fun Code(text: String, modifier: Modifier = Modifier) {
    CodeBox(rememberScrollState(), first = true, last = true, modifier) {
        Text(text, style = codeStyle(), softWrap = false)
    }
}

@Composable private fun codeStyle(): TextStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = GeistMonoFamily)

@Composable
private fun CodeBox(
    scroll: ScrollState,
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val top = if (first) KhepriTheme.radii.medium else 0.dp
    val bottom = if (last) KhepriTheme.radii.medium else 0.dp
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(top, top, bottom, bottom))
            .background(KhepriTheme.colors.muted)
            .horizontalScroll(scroll)
            .padding(horizontal = 12.dp)
            .padding(top = if (first) 12.dp else 0.dp, bottom = if (last) 12.dp else 0.dp)
    ) {
        content()
    }
}

@Composable
private fun Quote(text: String, modifier: Modifier = Modifier) {
    val bar = KhepriTheme.colors.signal
    Prose(
        text,
        modifier
            .drawBehind {
                val width = 3.dp.toPx()
                val x = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                drawRoundRect(bar, Offset(x, 0f), Size(width, size.height), CornerRadius(width / 2))
            }
            .padding(start = 14.dp),
        color = KhepriTheme.colors.mutedForeground,
    )
}

private const val TINT = 0.12f

@Preview
@Composable
private fun MarkdownPreview() {
    KhepriTheme {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            parseMarkdown("## The week\n\nFour **sessions**.\n\n- One long run\n1. Keep it\n> Rest\n\n---").forEach {
                MarkdownBlockText(it)
            }
        }
    }
}
