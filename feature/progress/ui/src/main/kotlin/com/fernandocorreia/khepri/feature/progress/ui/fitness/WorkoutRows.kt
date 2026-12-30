package com.fernandocorreia.khepri.feature.progress.ui.fitness

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.FitnessWorkout
import com.fernandocorreia.khepri.core.model.WorkoutKind
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.core.ui.durationText
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.kmText
import java.time.Duration
import java.time.ZoneId
import java.util.Locale
import kotlin.math.round
import kotlin.math.roundToInt

/** iOS `RecentWorkouts`: the last five of the month, and the way to the app's own list. */
@Composable
internal fun RecentWorkouts(
    workouts: List<FitnessWorkout>,
    thisWeek: Int,
    zone: ZoneId,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(horizontal = 4.dp).testTag("fitness-recent")) {
        CardHeader(
            stringResource(R.string.recent),
            detail = if (thisWeek > 0) stringResource(R.string.x_this_week, thisWeek) else null,
            action = stringResource(R.string.see_all),
            onAction = onSeeAll,
            tag = "fitness-see-all",
        )
        if (workouts.isEmpty()) BodyText(stringResource(R.string.no_workouts_in_the_last_month), quiet = true)
        workouts.take(SHOWN).forEachIndexed { index, workout ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = 58.dp), color = KhepriTheme.colors.hairline)
            WorkoutRow(workout, zone)
        }
    }
}

@Composable
private fun WorkoutRow(workout: FitnessWorkout, zone: ZoneId) {
    val day = dayAndMonth(workout.start.atZone(zone).toLocalDate(), appLocale())
    val time = timeOfDay(workout.start, zone)
    val isLarge = isLargeText()
    Row(
        Modifier.fillMaxWidth()
            .padding(vertical = 10.dp)
            .semantics(mergeDescendants = true) {}
            .testTag("fitness-workout"),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).background(KhepriTheme.colors.muted, CircleShape), Alignment.Center) {
            Icon(painterResource(workout.kind.icon()), contentDescription = null, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(workout.kind.text(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            QuietText(workout.detail())
            if (isLarge) QuietText("$day, $time")
        }
        if (!isLarge) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                QuietText(day)
                QuietText(time)
            }
        }
    }
}

/** "1h 51m", "50m", or "1h" on the hour, to the nearest minute and from a half to the even one, as iOS. */
@Composable
@ReadOnlyComposable
internal fun workoutTime(duration: Duration): String {
    val minutes = round(duration.seconds / SECONDS_PER_MINUTE).toInt()
    val hours = minutes / MINUTES_PER_HOUR
    return if (hours > 0 && minutes % MINUTES_PER_HOUR == 0) stringResource(R.string.x_h_3, hours)
    else durationText(minutes)
}

/** "6:08", in minutes however slow. */
internal fun paceClock(secondsPerKm: Double): String {
    val whole = secondsPerKm.roundToInt()
    return String.format(Locale.ROOT, "%d:%02d", whole / SECONDS_PER_MINUTE.toInt(), whole % SECONDS_PER_MINUTE.toInt())
}

/** "38m · 6.2 km · 6:08/km", with what there is. */
@Composable
private fun FitnessWorkout.detail(): String {
    val distance = km?.takeIf { it >= SHORTEST_KM }?.let { kmText(it) }
    val pace = paceSecondsPerKm?.let { stringResource(R.string.x_km_2, paceClock(it)) }
    return listOfNotNull(workoutTime(duration), distance, pace).joinToString(" · ")
}

@Composable
private fun WorkoutKind.text(): String =
    stringResource(
        when (this) {
            WorkoutKind.Walk -> R.string.walk
            WorkoutKind.Run -> R.string.run
            WorkoutKind.Ride -> R.string.ride
            WorkoutKind.Hike -> R.string.hike
            WorkoutKind.Swim -> R.string.swim
            WorkoutKind.Row -> R.string.row
            WorkoutKind.Elliptical -> R.string.elliptical
            WorkoutKind.Strength -> R.string.strength
            WorkoutKind.Core -> R.string.core
            WorkoutKind.Hiit -> R.string.hiit
            WorkoutKind.Yoga -> R.string.yoga
            WorkoutKind.Pilates -> R.string.pilates
            WorkoutKind.Stretching -> R.string.stretching
            WorkoutKind.Dance -> R.string.dance
            WorkoutKind.Stairs -> R.string.stairs
            WorkoutKind.Cardio -> R.string.cardio
            WorkoutKind.Other -> R.string.workout
        }
    )

@DrawableRes
private fun WorkoutKind.icon(): Int =
    when (this) {
        WorkoutKind.Walk -> R.drawable.ic_steps
        WorkoutKind.Run -> R.drawable.ic_exercise
        WorkoutKind.Ride -> ProgressR.drawable.ic_workout_ride
        WorkoutKind.Hike -> ProgressR.drawable.ic_workout_hike
        WorkoutKind.Swim -> ProgressR.drawable.ic_workout_swim
        WorkoutKind.Row -> ProgressR.drawable.ic_workout_row
        WorkoutKind.Strength -> R.drawable.ic_fitness
        WorkoutKind.Core,
        WorkoutKind.Pilates,
        WorkoutKind.Stretching -> ProgressR.drawable.ic_workout_balance
        WorkoutKind.Hiit -> ProgressR.drawable.ic_workout_sprint
        WorkoutKind.Yoga -> ProgressR.drawable.ic_workout_yoga
        WorkoutKind.Dance -> ProgressR.drawable.ic_workout_dance
        WorkoutKind.Stairs -> ProgressR.drawable.ic_workout_stairs
        WorkoutKind.Elliptical,
        WorkoutKind.Cardio,
        WorkoutKind.Other -> ProgressR.drawable.ic_workout_cardio
    }

private const val SHOWN = 5
private const val SECONDS_PER_MINUTE = 60.0
private const val MINUTES_PER_HOUR = 60
private const val SHORTEST_KM = 0.05
