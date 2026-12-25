package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.Instant
import java.time.LocalDate

/** Something being worked towards. [category] is one of [GOAL_CATEGORIES], or one this build does not know. */
data class Goal(
    val id: String,
    val title: String,
    val category: String,
    val status: GoalStatus,
    val due: LocalDate? = null,
    val milestonesDone: Int = 0,
    val milestonesTotal: Int = 0,
)

/** [Other] is a status this build does not know: not active, and not one to pick. */
enum class GoalStatus {
    Active,
    Achieved,
    Paused,
    Abandoned,
    Other,
}

/** One goal with why it matters, how its end is known, and what moved it: the latest of [notes] first. */
data class GoalDetail(
    val goal: Goal,
    val motivation: String,
    val success: String,
    val milestones: List<GoalMilestone>,
    val notes: List<GoalNote>,
)

data class GoalMilestone(val id: String, val title: String, val done: Boolean, val due: LocalDate? = null)

/** [progress] is how far along the goal was, 0 to 100, when the note says. */
data class GoalNote(val id: String, val text: String, val progress: Int?, val writtenAt: Instant)

/** What a goal is made of, as its form holds it. */
data class GoalDraft(
    val title: String = "",
    val motivation: String = "",
    val success: String = "",
    val category: String = "personal",
    val due: LocalDate? = null,
)

/** One thing done to a goal. */
sealed interface GoalChange {
    data class SetStatus(val status: GoalStatus) : GoalChange

    data class AddMilestone(val title: String) : GoalChange

    data class MarkMilestone(val id: String, val done: Boolean) : GoalChange

    /** Renames a milestone and moves its day; no [due] takes the day away. */
    data class EditMilestone(val id: String, val title: String, val due: LocalDate?) : GoalChange

    data class DeleteMilestone(val id: String) : GoalChange

    data class AddNote(val text: String, val progress: Int?) : GoalChange
}

/** The areas of life a goal can belong to, by the server's names and in its order. */
val GOAL_CATEGORIES: List<String> = listOf("fitness", "health", "work", "learning", "personal", "other")
