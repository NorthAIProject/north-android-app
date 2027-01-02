package com.fernandocorreia.khepri.shortcuts

import android.content.Context
import android.content.Intent
import com.fernandocorreia.khepri.MainActivity
import com.fernandocorreia.khepri.core.navigation.AppDestination

/**
 * What a launcher shortcut hands [MainActivity]. Not a link: two of these places have none, and a link can come from
 * any web page. Another app can send it too, so a place only opens something, and never saves.
 */
internal object ShortcutIntent {
    private const val ACTION = "com.fernandocorreia.khepri.SHORTCUT"
    private const val PLACE = "place"
    private const val EXERCISE = "exercise"

    enum class Place {
        Capture,
        CheckIn,
        Workout,
        Exercise,
    }

    fun to(context: Context, place: Place, exercise: String? = null): Intent =
        Intent(context, MainActivity::class.java)
            .setAction(ACTION)
            .putExtra(PLACE, place.name)
            .putExtra(EXERCISE, exercise)

    /** Where [intent] leads, unless it is no shortcut's or Android replays it from the recents list. */
    fun destination(intent: Intent): AppDestination? {
        val replayed = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (intent.action != ACTION || replayed) return null
        return when (Place.entries.firstOrNull { it.name == intent.getStringExtra(PLACE) }) {
            Place.Capture -> AppDestination.QuickAdd
            Place.CheckIn -> AppDestination.CheckInFlow
            Place.Workout -> AppDestination.NextWorkout(start = true)
            Place.Exercise -> intent.getStringExtra(EXERCISE)?.let(AppDestination::Exercise)
            null -> null
        }
    }
}
