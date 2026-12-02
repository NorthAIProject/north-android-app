package com.fernandocorreia.khepri.feature.checkins.domain.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * A day's check-in as the server holds it. [source] is the server's open label for where it was first filed ("ios",
 * "web", "siri", ...). [celebration] is set only on the answer to the save that created the day's check-in.
 */
data class SavedCheckIn(
    val id: String,
    val date: LocalDate,
    val mood: Int,
    val energy: Int,
    val stress: Int?,
    val sleepQuality: Int?,
    val wins: String,
    val challenges: String,
    val notes: String,
    val tags: List<String>,
    val relatedGoalId: String?,
    val relatedGoalTitle: String?,
    val source: String,
    val createdAt: Instant,
    val updatedAt: Instant,
    val celebration: CheckInCelebration? = null,
) {
    /** iOS `wasEdited`: changed after it was filed. A save within the first minute is the same sitting. */
    val wasEdited: Boolean
        get() = Duration.between(createdAt, updatedAt) > Duration.ofMinutes(1)
}

/** iOS `CheckInCelebration`: what creating today's check-in earned, a [moment] or just the haptic. */
data class CheckInCelebration(val moment: CheckInMoment?)

/** A moment the save earned. [kind] is open: streak, perfect_week, rest_day_earned, comeback, or one added later. */
data class CheckInMoment(val kind: String, val title: String, val body: String)
