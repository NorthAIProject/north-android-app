package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The width of the widest of [texts] in [style], so a column of times or dates lines up at any font scale and in 12 h
 * clocks, where iOS fixes the width.
 */
@Composable
internal fun columnWidth(texts: List<String>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val widest = texts.maxOfOrNull { measurer.measure(it, style, maxLines = 1).size.width } ?: 0
    return with(LocalDensity.current) { widest.toDp() } + 1.dp
}
