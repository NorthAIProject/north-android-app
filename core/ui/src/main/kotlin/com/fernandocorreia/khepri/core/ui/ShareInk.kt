package com.fernandocorreia.khepri.core.ui

import androidx.compose.ui.graphics.Color

/** The inks of a shared picture, the same in every appearance. */
public object ShareInk {
    /** Warm Ivory, the brand's light ink on navy. */
    public val Ivory: Color = Color(0xFFF6F2EA)

    /** Solar Gold, for the one thing the picture celebrates. */
    public val Gold: Color = Color(0xFFE8B65C)

    /** Second to the figures: a date, a label. */
    public val Quiet: Color = Ivory.copy(alpha = 0.75f)
    public val Faint: Color = Ivory.copy(alpha = 0.7f)
    internal val ArmorNavy = Color(0xFF1B2A40)
    internal val ObsidianNavy = Color(0xFF0B111C)
}
