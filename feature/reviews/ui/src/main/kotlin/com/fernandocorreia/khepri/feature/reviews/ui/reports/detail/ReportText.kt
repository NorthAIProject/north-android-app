package com.fernandocorreia.khepri.feature.reviews.ui.reports.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.inlineMarkdown
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlock
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownBlockText
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownDocument

/**
 * The opening as the coach's voice, set apart by a bar in the agent's colour, then each section on its own card. A
 * briefing has no headings, so it is all opening.
 */
@Composable
internal fun ReportText(text: MarkdownDocument, modifier: Modifier = Modifier) {
    SelectionContainer(modifier.testTag("report-text")) {
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
            if (text.lead.isNotEmpty()) Lead(text.lead)
            text.sections.forEach { section ->
                SurfaceCard {
                    Eyebrow(section.heading, Modifier.semantics { heading() })
                    Blocks(section.blocks, Modifier.padding(top = KhepriTheme.spacing.md))
                }
            }
        }
    }
}

/** Blocks one under the other. */
@Composable
internal fun Blocks(blocks: List<MarkdownBlock>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        blocks.forEach { MarkdownBlockText(it) }
    }
}

@Composable
private fun Lead(blocks: List<MarkdownBlock>) {
    val bar = KhepriTheme.colors.agent
    Column(
        Modifier.fillMaxWidth()
            .drawBehind {
                val width = 3.dp.toPx()
                val left = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - width
                drawRoundRect(bar, Offset(left, 0f), Size(width, size.height), CornerRadius(width / 2))
            }
            .padding(start = KhepriTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
    ) {
        blocks.forEach { if (it is MarkdownBlock.Paragraph) Opening(it.text) else MarkdownBlockText(it) }
    }
}

@Composable
private fun Opening(text: String) {
    val link = KhepriTheme.colors.signal
    val code = KhepriTheme.colors.muted
    Text(
        remember(text, link, code) { inlineMarkdown(text, link, code) },
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 30.sp),
        fontWeight = FontWeight.Light,
    )
}
