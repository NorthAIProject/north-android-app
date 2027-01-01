package com.fernandocorreia.khepri.feature.widgets.ui.content

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.widgets.domain.model.QuickChoice
import com.fernandocorreia.khepri.feature.widgets.domain.model.TapState
import com.fernandocorreia.khepri.feature.widgets.domain.model.WidgetFace
import com.fernandocorreia.khepri.feature.widgets.ui.BackToMoodTap
import com.fernandocorreia.khepri.feature.widgets.ui.CHOICE
import com.fernandocorreia.khepri.feature.widgets.ui.FileCheckInTap
import com.fernandocorreia.khepri.feature.widgets.ui.PickMoodTap
import com.fernandocorreia.khepri.feature.widgets.ui.R as WidgetR

/** iOS `CheckInWidgetView`. */
@Composable
internal fun CheckInContent(face: WidgetFace, words: Context) {
    when (face) {
        WidgetFace.SignIn -> WidgetMessage(words, isSignedIn = false)
        WidgetFace.Unreachable -> WidgetMessage(words, isSignedIn = true)
        is WidgetFace.Day ->
            WidgetCard("khepri://check-ins") {
                Column(GlanceModifier.fillMaxSize()) {
                    when {
                        face.glance.day.isCheckedIn -> CheckedIn(face.glance.day.streak, words)
                        face.mood != null -> Energy(face, words)
                        else -> Mood(face, words)
                    }
                }
            }
    }
}

@Composable
private fun ColumnScope.Mood(face: WidgetFace.Day, words: Context) {
    Question(R.string.hows_today, face, words, contentWidth)
    Failure(face, words)
    Spacer(GlanceModifier.defaultWeight())
    Choices(MOODS, face, words) { actionRunCallback<PickMoodTap>(it) }
}

@Composable
private fun ColumnScope.Energy(face: WidgetFace.Day, words: Context) {
    val back = if (isLow) LOW_BACK else BACK
    Row(GlanceModifier.fillMaxWidth()) {
        Column(GlanceModifier.defaultWeight()) {
            Question(R.string.and_your_energy, face, words, contentWidth - back)
        }
        Box(
            GlanceModifier.size(back).clickable(actionRunCallback<BackToMoodTap>()).semantics {
                contentDescription = words.getString(R.string.back_to_mood)
            },
            contentAlignment = Alignment.Center,
        ) {
            Symbol(WidgetR.drawable.ic_widget_back, WidgetColors.quiet)
        }
    }
    Failure(face, words)
    Spacer(GlanceModifier.defaultWeight())
    Choices(ENERGIES, face, words) { actionRunCallback<FileCheckInTap>(it) }
}

private val BACK = 48.dp
private val LOW_BACK = 36.dp

/** Without room for both, a tap that did not save is said in the question's place. */
private val isCrowded: Boolean
    @Composable get() = isLow || isLargeText

@Composable
private fun Question(@StringRes text: Int, face: WidgetFace.Day, words: Context, room: Dp) {
    val isFailure = isCrowded && face.tap == TapState.CheckInNotSaved
    Line(
        words.getString(if (isFailure) R.string.that_did_not_save else text),
        16.sp,
        color = if (isFailure) WidgetColors.error else WidgetColors.text,
        weight = FontWeight.Medium,
        lines = if (isLow) 1 else 2,
        room = room,
        least = 12.dp,
    )
}

@Composable
private fun Failure(face: WidgetFace.Day, words: Context) {
    if (!isCrowded && face.tap == TapState.CheckInNotSaved) {
        Line(
            words.getString(R.string.that_did_not_save),
            12.sp,
            color = WidgetColors.error,
            room = contentWidth,
            least = 9.dp,
        )
    }
}

private val CHOICE_GAP = 4.dp
private val ICON_AND_GAP = 26.dp

private class Choice(val value: QuickChoice, @StringRes val title: Int, @DrawableRes val icon: Int)

private val MOODS =
    listOf(
        Choice(QuickChoice.Low, R.string.low, WidgetR.drawable.ic_widget_mood_low),
        Choice(QuickChoice.Middle, R.string.okay, WidgetR.drawable.ic_widget_mood_middle),
        Choice(QuickChoice.High, R.string.good, WidgetR.drawable.ic_widget_mood_high),
    )

private val ENERGIES =
    listOf(
        Choice(QuickChoice.Low, R.string.drained, WidgetR.drawable.ic_widget_energy_low),
        Choice(QuickChoice.Middle, R.string.ok, WidgetR.drawable.ic_widget_energy_middle),
        Choice(QuickChoice.High, R.string.full, WidgetR.drawable.ic_widget_energy_high),
    )

@Composable
private fun Choices(
    choices: List<Choice>,
    face: WidgetFace.Day,
    words: Context,
    onTap: (ActionParameters) -> Action,
) {
    val room = (contentWidth - CHOICE_GAP * (choices.size - 1)) / choices.size - 2.dp
    val sizes = choices.map {
        LocalContext.current.fitting(words.getString(it.title), 11.sp, room, lines = 1, least = 9.dp)
    }
    // One size for the three, or no words at all.
    val labelSize = if (null in sizes) null else sizes.filterNotNull().minBy { it.value }
    Row(GlanceModifier.fillMaxWidth()) {
        choices.forEachIndexed { index, choice ->
            if (index > 0) Spacer(GlanceModifier.width(CHOICE_GAP))
            ChoiceButton(
                choice.icon,
                words.getString(choice.title),
                onTap(actionParametersOf(CHOICE to choice.value.name)),
                isOn = face.tap != TapState.Saving,
                labelSize = labelSize,
                modifier = GlanceModifier.defaultWeight(),
            )
        }
    }
}

@Composable
private fun ColumnScope.CheckedIn(streak: Int, words: Context) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Symbol(WidgetR.drawable.ic_widget_checked_in, WidgetColors.done)
        Spacer(GlanceModifier.width(6.dp))
        Line(
            words.getString(R.string.checked_in),
            16.sp,
            color = WidgetColors.done,
            weight = FontWeight.Medium,
            room = contentWidth - ICON_AND_GAP,
            least = 12.dp,
        )
    }
    Spacer(GlanceModifier.defaultWeight())
    Row(verticalAlignment = Alignment.CenterVertically) {
        Symbol(WidgetR.drawable.ic_widget_streak, WidgetColors.flame)
        Spacer(GlanceModifier.width(6.dp))
        Line(
            if (streak == 1) words.getString(R.string.text_1_day_in_a_row)
            else words.getString(R.string.x_days_in_a_row, streak),
            14.sp,
            lines = if (isLow) 1 else 2,
            room = contentWidth - ICON_AND_GAP,
            least = 12.dp,
        )
    }
}
