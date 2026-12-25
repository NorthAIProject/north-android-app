package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** A quiet mark beside words that already say what it means. It grows with them. */
@Composable
internal fun InlineIcon(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    tint: Color = KhepriTheme.colors.mutedForeground,
) {
    Icon(
        painterResource(icon),
        contentDescription = null,
        modifier = modifier.size(with(LocalDensity.current) { 16.sp.toDp() }),
        tint = tint,
    )
}
