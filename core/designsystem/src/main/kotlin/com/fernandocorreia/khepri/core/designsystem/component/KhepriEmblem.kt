package com.fernandocorreia.khepri.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.R
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriColors
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/**
 * The Rumosol emblem (iOS `NorthBrand.mark`), in the theme's appearance rather than the system's. Fixed brand colours,
 * never tinted. Below 48 dp it is the small cut, the figure and its star, because the four symbols blur. Decorative:
 * the wordmark beside it carries the name.
 */
@Composable
public fun KhepriEmblem(size: Dp, modifier: Modifier = Modifier) {
    val dark = KhepriTheme.colors == KhepriColors.Dark
    val drawable =
        if (size < SmallCutBelow) {
            if (dark) R.drawable.khepri_emblem_dark_small else R.drawable.khepri_emblem_light_small
        } else {
            if (dark) R.drawable.khepri_emblem_dark else R.drawable.khepri_emblem_light
        }
    Image(
        painter = painterResource(drawable),
        contentDescription = null,
        modifier = modifier.size(size),
    )
}

private val SmallCutBelow = 48.dp

@Preview
@Composable
private fun KhepriEmblemPreview() {
    KhepriTheme { KhepriEmblem(120.dp) }
}
