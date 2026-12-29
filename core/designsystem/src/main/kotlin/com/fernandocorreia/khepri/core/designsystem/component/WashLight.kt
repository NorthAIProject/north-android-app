package com.fernandocorreia.khepri.core.designsystem.component

import androidx.compose.ui.graphics.Color
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriColors

/** One light of the wash: its colour, and its centre in the wash's own unit square. */
internal class WashLight(val color: (KhepriColors) -> Color, val x: Float, val y: Float)

/** `ThemeTokensTest` samples text contrast from the same values. */
internal val WashLights =
    listOf(
        WashLight({ it.washTeal }, x = 0.1f, y = 0.05f),
        WashLight({ it.washOrange }, x = 0.95f, y = 0.1f),
        WashLight({ it.washViolet }, x = 0.6f, y = 0.55f),
    )
internal const val WASH_REACH = 0.75f
