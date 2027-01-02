package com.fernandocorreia.khepri.feature.widgets.ui.content

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import com.fernandocorreia.khepri.core.common.GlanceSession
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.TapState
import com.fernandocorreia.khepri.feature.widgets.domain.model.WidgetFace

/** iOS `TodayWidgetView`. */
@Composable
internal fun TodayContent(face: WidgetFace, words: Context) {
    when (face) {
        WidgetFace.SignIn -> WidgetMessage(words, isSignedIn = false)
        WidgetFace.Unreachable -> WidgetMessage(words, isSignedIn = true)
        is WidgetFace.Day -> if (isMedium) MediumToday(face, words) else SmallToday(face.glance, words)
    }
}

@Composable
private fun SmallToday(glance: Glance, words: Context) {
    val isForToday = (glance.session as? GlanceSession.Planned)?.isToday == true
    WidgetCard(if (isForToday) "khepri://training/next" else "khepri://today") {
        Column(GlanceModifier.fillMaxSize()) {
            SessionLabel(glance, words, contentWidth, hasEyebrow = !(isLow && isLargeText))
            Spacer(GlanceModifier.defaultWeight())
            StreakLine(glance.day, words, contentWidth)
            Spacer(GlanceModifier.height(if (isLow) 4.dp else 8.dp))
            WaterBar(glance, contentWidth, GlanceModifier.spoken(glance.day, words))
        }
    }
}

@Composable
private fun MediumToday(face: WidgetFace.Day, words: Context) {
    WidgetCard("khepri://today") { if (isLargeText) LargeTextToday(face, words) else WideToday(face, words) }
}

/** The small widget's content on the left, water and its buttons on the right. */
@Composable
private fun WideToday(face: WidgetFace.Day, words: Context) {
    val half = (contentWidth - COLUMN_GAP) / 2
    Row(GlanceModifier.fillMaxSize()) {
        Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
            SessionLabel(face.glance, words, half)
            Spacer(GlanceModifier.defaultWeight())
            StreakLine(face.glance.day, words, half)
        }
        Spacer(GlanceModifier.width(COLUMN_GAP))
        Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
            val isFailed = face.tap == TapState.GlassNotSaved
            if (isFailed) NotSaved(words, half) else if (!isLow) Eyebrow(words.getString(R.string.water_2))
            if (!isFailed || !isLow) WaterAmount(face.glance.day, words, half)
            Spacer(GlanceModifier.height(if (isLow) 2.dp else 6.dp))
            WaterBar(face.glance, half)
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth()) {
                GlassButton(face, words, GlanceModifier.defaultWeight())
                if (!face.glance.day.isCheckedIn && half >= BOTH_BUTTONS) CheckInButton(words)
            }
        }
    }
}

/** The session over one row with the water and its button, which comes before all else here; no streak. */
@Composable
private fun LargeTextToday(face: WidgetFace.Day, words: Context) {
    val day = face.glance.day
    val hasCheckIn = !day.isCheckedIn && contentWidth >= LARGE_TEXT_CHECK_IN
    val besides = GLASS + COLUMN_GAP / 2 + if (hasCheckIn) CHECK_IN + BUTTON_GAP else 0.dp
    Column(GlanceModifier.fillMaxSize()) {
        if (face.tap == TapState.GlassNotSaved) NotSaved(words, contentWidth)
        if (face.tap != TapState.GlassNotSaved || !isLow) {
            SessionLabel(
                face.glance,
                words,
                contentWidth,
                hasEyebrow = !isLow && face.tap != TapState.GlassNotSaved,
            )
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WaterAmount(day, words, contentWidth - besides, GlanceModifier.defaultWeight())
            GlassButton(face, words, GlanceModifier.width(GLASS))
            if (hasCheckIn) CheckInButton(words)
        }
    }
}

private val COLUMN_GAP = 16.dp
private val GLASS = 128.dp

/** With less than this the glass keeps its label and the check-in button goes: the other widget is for that. */
private val BOTH_BUTTONS = 140.dp
private val LARGE_TEXT_CHECK_IN = 272.dp
