package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriEmblem
import com.fernandocorreia.khepri.core.designsystem.component.ribbonLine
import com.fernandocorreia.khepri.core.designsystem.theme.GeistFamily
import com.fernandocorreia.khepri.core.designsystem.theme.MarcellusFamily

/** 4:5, the size a feed post or a message preview shows whole: 1080 x 1350 at [SHARE_CARD_SCALE]. */
public val ShareCardSize: DpSize = DpSize(360.dp, 450.dp)
public const val SHARE_CARD_SCALE: Int = 3

/** Text on a shared picture. A picture looks the same on every screen, so nothing is taken from the theme round it. */
public fun shareTextStyle(size: Int, weight: FontWeight = FontWeight.Normal, color: Color = ShareInk.Ink): TextStyle =
    TextStyle(
        color = color,
        fontSize = size.sp,
        fontFamily = GeistFamily,
        fontWeight = weight,
    )

/**
 * The navy card every shared picture is: the emblem, [heading] with [detail] under it, [content] in what room is left,
 * and the address.
 */
@Composable
public fun ShareCard(
    heading: String,
    detail: String?,
    modifier: Modifier = Modifier,
    headingSize: Int = HEADING_SIZE,
    content: @Composable ColumnScope.() -> Unit,
) {
    // The text of the screen it is drawn in would lend it its line height.
    CompositionLocalProvider(LocalTextStyle provides TextStyle.Default) {
        Column(
            modifier
                .size(ShareCardSize)
                .background(Brush.linearGradient(listOf(ShareInk.colors.secondary, ShareInk.colors.background)))
                .ribbonLine(ShareInk.colors)
                .padding(28.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                KhepriEmblem(22.dp)
                Text(BRAND, style = brandText(BRAND_SIZE).copy(letterSpacing = 1.sp))
            }
            // A long one is smaller rather than on two lines: the room under it is counted.
            ShrinkingText(heading, brandText(headingSize), Modifier.padding(top = 12.dp), fontWeight = null)
            detail?.let {
                Text(it, Modifier.padding(top = 2.dp), style = shareTextStyle(DETAIL_SIZE, color = ShareInk.Quiet))
            }
            Column(Modifier.weight(1f).fillMaxWidth(), content = content)
            Text(ADDRESS, style = shareTextStyle(ADDRESS_SIZE, FontWeight.Medium, ShareInk.Faint))
        }
    }
}

private fun brandText(size: Int) = TextStyle(color = ShareInk.Ink, fontSize = size.sp, fontFamily = MarcellusFamily)

private const val BRAND = "Rumosol"
private const val ADDRESS = "rumosol.com"
private const val BRAND_SIZE = 17
private const val HEADING_SIZE = 32
private const val DETAIL_SIZE = 15
private const val ADDRESS_SIZE = 13
