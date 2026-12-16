package com.fernandocorreia.khepri.feature.checkins.domain.model

/** An active goal a check-in can be about. */
data class GoalOption(val id: String, val title: String)

/**
 * Today's check-in as filled in, iOS `CheckInForm`. A save overwrites every field on the server, so [wins],
 * [challenges] and [notes] are always sent, empty when blank; a null [stress], [sleepQuality] or [relatedGoalId] clears
 * it.
 */
data class CheckInForm(
    val mood: Int,
    val energy: Int,
    val stress: Int?,
    val sleepQuality: Int?,
    val tags: List<String>,
    val relatedGoalId: String?,
    val wins: String,
    val challenges: String,
    val notes: String,
)

/** iOS `CheckInTags`: tags as typed into one comma-separated field. */
object CheckInTags {
    /** Trimmed, without a leading `#`, empty ones dropped, each kept once (ignoring case) in the order written. */
    fun parse(text: String): List<String> =
        text
            .split(',')
            .map { it.trim() }
            .map { if (it.startsWith("#")) it.drop(1).trim() else it }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }

    fun text(tags: List<String>): String = tags.joinToString(", ")
}
