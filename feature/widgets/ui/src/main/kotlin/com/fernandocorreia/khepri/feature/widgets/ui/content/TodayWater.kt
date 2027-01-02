package com.fernandocorreia.khepri.feature.widgets.ui.content

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider
import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.TapState
import com.fernandocorreia.khepri.feature.widgets.domain.model.WidgetFace
import com.fernandocorreia.khepri.feature.widgets.ui.LogGlassTap
import com.fernandocorreia.khepri.feature.widgets.ui.R as WidgetR

@Composable
internal fun NotSaved(words: Context, room: Dp) =
    Eyebrow(words.getString(R.string.that_did_not_save), room, WidgetColors.error)

@Composable
internal fun WaterAmount(day: DayNumbers, words: Context, room: Dp, modifier: GlanceModifier = GlanceModifier) {
    Line(
        words.getString(R.string.x_ml, day.waterMl),
        20.sp,
        modifier.spoken(day, words),
        room = room,
        least = 14.dp,
    )
}

/**
 * Drawn by hand, because Glance's own indicator has colours of its own before Android 12. [room] is its whole width.
 */
@Composable
internal fun WaterBar(glance: Glance, room: Dp, modifier: GlanceModifier = GlanceModifier) {
    Box(modifier.fillMaxWidth().height(BAR).bar(WidgetColors.track)) {
        val filled = room * glance.waterFraction
        // Narrower than it is high, its corners would be wrong.
        if (glance.waterFraction > 0f)
            Spacer(GlanceModifier.width(maxOf(filled, BAR)).height(BAR).bar(WidgetColors.water))
    }
}

/** "Water, 1250 of 2500 ml", for the amount or, without one, the bar. */
internal fun GlanceModifier.spoken(day: DayNumbers, words: Context) = semantics {
    contentDescription = words.getString(R.string.water_x_of_x_ml, day.waterMl, day.waterTargetMl)
}

private val BAR = 6.dp

private fun GlanceModifier.bar(color: ColorProvider) =
    background(ImageProvider(WidgetR.drawable.widget_bar), ContentScale.FillBounds, ColorFilter.tint(color))

@Composable
internal fun GlassButton(face: WidgetFace.Day, words: Context, modifier: GlanceModifier = GlanceModifier) {
    WidgetButton(
        R.drawable.ic_add,
        words.getString(R.string.text_250_ml),
        actionRunCallback<LogGlassTap>(),
        modifier,
        isOn = face.tap != TapState.Saving,
        spoken = words.getString(R.string.log_water) + ", " + words.getString(R.string.text_250_ml),
    )
}

@Composable
internal fun CheckInButton(words: Context) {
    Row {
        Spacer(GlanceModifier.width(BUTTON_GAP))
        WidgetButton(
            WidgetR.drawable.ic_widget_checked_in,
            null,
            open(LocalContext.current, "khepri://check-ins"),
            GlanceModifier.width(CHECK_IN),
            spoken = words.getString(R.string.check_in),
        )
    }
}

internal val BUTTON_GAP = 8.dp
internal val CHECK_IN = 48.dp
