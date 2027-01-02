package com.fernandocorreia.khepri.feature.widgets.ui.content

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriColors
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.widgets.ui.R as WidgetR

/** From this width on a widget is iOS's medium one, below it the small one. */
private val MEDIUM_WIDTH = 250.dp

/** Below this height there is no room for everything: each widget says what it leaves out. */
private val FULL_HEIGHT = 145.dp

internal val isMedium: Boolean
    @Composable get() = LocalSize.current.width >= MEDIUM_WIDTH

internal val isLow: Boolean
    @Composable get() = LocalSize.current.height < FULL_HEIGHT

/** What the card leaves for its content. */
internal val contentWidth: Dp
    @Composable get() = LocalSize.current.width - CARD_PADDING * 2

/** Beyond this, things that sit side by side no longer fit. */
internal val isLargeText: Boolean
    @Composable get() = LocalContext.current.resources.configuration.fontScale > LARGE_TEXT

private const val LARGE_TEXT = 1.3f

/** The app's colours. The system picks light or dark, as for everything on the home screen. */
internal object WidgetColors {
    val card = both { it.card }
    val text = both { it.foreground }
    val quiet = both { it.mutedForeground }
    val button = both { it.secondary }
    val action = both { it.signalText }
    val done = both { it.signal }
    val water = both { it.dayWater }
    val track = both { it.secondary }
    val flame = both { it.ember }
    val error = both { it.destructive }

    private fun both(pick: (KhepriColors) -> Color): ColorProvider =
        ColorProvider(day = pick(KhepriColors.Light), night = pick(KhepriColors.Dark))
}

internal fun open(context: Context, link: String): Action =
    actionStartActivity(Intent(Intent.ACTION_VIEW, link.toUri()).setPackage(context.packageName))

@Composable
internal fun WidgetCard(link: String, content: @Composable () -> Unit) {
    Box(
        GlanceModifier.fillMaxSize()
            .appWidgetBackground()
            .systemCorners()
            .background(
                ImageProvider(WidgetR.drawable.widget_background),
                ContentScale.FillBounds,
                ColorFilter.tint(WidgetColors.card),
            )
            .clickable(open(LocalContext.current, link))
            .padding(horizontal = CARD_PADDING, vertical = if (isLow) LOW_PADDING else CARD_PADDING),
        content = content,
    )
}

private val CARD_PADDING = 14.dp
private val LOW_PADDING = 12.dp

/** Before Android 12 the background's own corners are the only ones. */
private fun GlanceModifier.systemCorners() =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        cornerRadius(android.R.dimen.system_app_widget_background_radius)
    } else this

/**
 * With [room] it shrinks to fit that width, at most to [least]: unless told otherwise, its size at normal text size.
 */
@Composable
internal fun Line(
    text: String,
    size: TextUnit,
    modifier: GlanceModifier = GlanceModifier,
    color: ColorProvider = WidgetColors.text,
    weight: FontWeight = FontWeight.Normal,
    lines: Int = 1,
    room: Dp? = null,
    least: Dp = size.value.dp,
) {
    val fitted = if (room == null) size else LocalContext.current.shrunk(text, size, room, lines, least)
    Text(text, modifier, TextStyle(color, fitted, weight), lines)
}

/** iOS's tracked capitals over a value. */
@Composable
internal fun Eyebrow(text: String, room: Dp? = null, color: ColorProvider = WidgetColors.quiet) =
    Line(text, 11.sp, color = color, weight = FontWeight.Medium, room = room, least = 9.dp)

@Composable
internal fun Symbol(@DrawableRes icon: Int, tint: ColorProvider, modifier: GlanceModifier = GlanceModifier) =
    Image(ImageProvider(icon), null, modifier.size(20.dp), colorFilter = ColorFilter.tint(tint))

@Composable
internal fun WidgetMessage(words: Context, isSignedIn: Boolean) {
    WidgetCard("khepri://today") {
        Line(
            words.getString(
                if (isSignedIn) R.string.rumosol_could_not_be_reached else R.string.open_rumosol_to_sign_in
            ),
            14.sp,
            color = WidgetColors.quiet,
            lines = 4,
        )
    }
}
