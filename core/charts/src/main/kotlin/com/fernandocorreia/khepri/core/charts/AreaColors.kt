package com.fernandocorreia.khepri.core.charts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** What [AreaBars] and its [AreaLegend] are drawn in: the app's own colours, or a shared picture's. */
@Immutable
public data class AreaColors(
    val training: Color,
    val food: Color,
    val checkIn: Color,
    val track: Color,
    val label: Color,
) {
    public companion object {
        @Composable
        public fun app(): AreaColors =
            with(KhepriTheme.colors) { AreaColors(signal, dayFood, ember, border, mutedForeground) }
    }
}
