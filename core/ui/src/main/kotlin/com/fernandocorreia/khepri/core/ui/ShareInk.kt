package com.fernandocorreia.khepri.core.ui

import androidx.compose.ui.graphics.Color
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriColors

/** The inks of a shared picture: the dark theme's, in every appearance. */
public object ShareInk {
    public val colors: KhepriColors = KhepriColors.Dark
    public val Ink: Color = colors.foreground

    /** Second to the figures: a date, a label. */
    public val Quiet: Color = Ink.copy(alpha = 0.75f)
    public val Faint: Color = Ink.copy(alpha = 0.7f)
}
