package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.Outcome
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalTime

/** Today in a few numbers, for what is drawn outside the app's screens. Answered by the today feature's data. */
public interface DayAtAGlance {
    /** Asks the server. An open Today shows the same answer. */
    public suspend fun read(): Outcome<DayNumbers>

    /** Logs a drink. Never retried by itself: a second try would log twice. */
    public suspend fun logWater(ml: Int): Outcome<Unit>
}

public data class DayNumbers(
    val streak: Int,
    val isCheckedIn: Boolean,
    val waterMl: Int,
    val waterTargetMl: Int,
)

/** The training to show beside the day. Answered by the training feature's data. */
public fun interface SessionAtAGlance {
    /** Today's session once it is done, otherwise the next one; null without a plan. */
    public suspend fun read(): Outcome<GlanceSession?>
}

public sealed interface GlanceSession {
    public val focus: String

    /** [weekday] is null when the server names a day this app does not know. */
    public data class Planned(
        override val focus: String,
        val weekday: DayOfWeek?,
        val time: LocalTime?,
        val isToday: Boolean,
    ) : GlanceSession

    /** [length] is null when the server could not say. */
    public data class Done(override val focus: String, val length: Duration?) : GlanceSession
}

/**
 * A check-in of a mood and an energy alone, filed without the app's own form (iOS `QuickCheckInFiler`). Answered by the
 * check-ins feature's data.
 */
public fun interface QuickCheckIn {
    /**
     * Files nothing when today has a check-in: a save replaces every field, and would wipe its notes. Never retried.
     */
    public suspend fun file(mood: Int, energy: Int, from: QuickCheckInSource): Outcome<QuickCheckInEnd>
}

/** Where it was tapped, as the server calls it. */
public enum class QuickCheckInSource(public val label: String) {
    Widget("widget"),
    Notification("notification"),
}

/** Today has a check-in now: this one when [isNew], otherwise the one that was there. */
public data class QuickCheckInEnd(val isNew: Boolean, val streak: Int)
