package com.fernandocorreia.khepri.feature.widgets.ui.content

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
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
        modifier.semantics {
            contentDescription = words.getString(R.string.water_x_of_x_ml, day.waterMl, day.waterTargetMl)
        },
        room = room,
        least = 14.dp,
    )
}

@Composable
internal fun WaterBar(glance: Glance, words: Context) {
    LinearProgressIndicator(
        glance.waterFraction,
        GlanceModifier.fillMaxWidth().height(6.dp).semantics {
            contentDescription = words.getString(R.string.water_x_of_x_ml, glance.day.waterMl, glance.day.waterTargetMl)
        },
        WidgetColors.water,
        WidgetColors.track,
    )
}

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
