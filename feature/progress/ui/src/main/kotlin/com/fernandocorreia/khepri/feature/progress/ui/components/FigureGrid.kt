package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.isLargeText

/** The headline numbers of a page two by two, one under another at large text. Each reads as one element. */
@Composable
internal fun FigureGrid(figures: List<Figure>, modifier: Modifier = Modifier) {
    val spacing = KhepriTheme.spacing
    val columns = if (isLargeText()) 1 else 2
    GroupedRow(modifier, merged = false) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(spacing.md)) {
            figures.chunked(columns).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.lg)) {
                    pair.forEach { FigureCell(it, Modifier.weight(1f)) }
                    repeat(columns - pair.size) { Column(Modifier.weight(1f)) {} }
                }
            }
        }
    }
}

@Composable
private fun FigureCell(figure: Figure, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(2.dp)) {
        Eyebrow(figure.label)
        ShrinkingText(
            figure.value,
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = TABULAR),
            color = KhepriTheme.colors.foreground,
        )
        figure.note?.let { QuietText(it) }
    }
}
