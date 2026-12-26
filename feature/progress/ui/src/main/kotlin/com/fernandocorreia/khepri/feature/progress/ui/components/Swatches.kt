package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** What the colours of a chart mean, one beside another. */
@Composable
internal fun SwatchKeys(keys: List<Pair<Color, String>>, modifier: Modifier = Modifier) {
    FlowRow(modifier, Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
        keys.forEach { (color, label) ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Swatch(color)
                QuietText(label)
            }
        }
    }
}

@Composable
internal fun Swatch(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(10.dp).background(color, RoundedCornerShape(2.dp)))
}
