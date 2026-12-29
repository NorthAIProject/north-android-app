package com.fernandocorreia.khepri.feature.today.domain.model

/** A new person's first seven days. [status] is open: only an `active` week shows anything. */
data class FirstWeek(
    val status: String,
    val day: Int,
    val totalDays: Int,
    val days: List<FirstWeekDay>,
    val doneToday: Boolean,
    val doneCount: Int,
    /** The small thing to do today. */
    val action: String?,
    /** Written once the week is finished. */
    val review: FirstWeekReview?,
) {
    private val isActive: Boolean
        get() = status == "active"

    val isUnderWay: Boolean
        get() = isActive && day in 1..totalDays

    val reviewReady: Boolean
        get() = isActive && day >= totalDays

    /** Past its last day and not yet looked back on. */
    val isOver: Boolean
        get() = isActive && day > totalDays

    val showsCard: Boolean
        get() = isUnderWay || reviewReady

    /** On day three, every day so far done. */
    val threeForThree: Boolean
        get() = day == STREAK && (1..STREAK).all { wanted -> days.any { it.day == wanted && it.done } }

    private companion object {
        const val STREAK = 3
    }
}

data class FirstWeekDay(val day: Int, val done: Boolean)

data class FirstWeekReview(val text: String, val daysDone: Int)

/**
 * The coach's one unprompted message of the day. Once answered, [actions] is empty and [outcome] says what came of it.
 */
data class Outreach(
    val id: String,
    val trigger: String,
    val body: String,
    val actions: List<String>,
    val outcome: String?,
) {
    /** It carries the lighter day's own answers, so that card stays away. */
    val coversRecovery: Boolean
        get() = trigger == "low_recovery"
}

/** Today's sets cut to about 60%: [offered] on a low morning, or already taken, by the person or [byCoach]. */
data class LighterDay(
    val offered: Boolean,
    val session: String?,
    val reason: String?,
    val lighter: Boolean,
    val byCoach: Boolean,
)

/** A news item. [url] is always a web address. */
data class Headline(val title: String, val source: String, val url: String)
