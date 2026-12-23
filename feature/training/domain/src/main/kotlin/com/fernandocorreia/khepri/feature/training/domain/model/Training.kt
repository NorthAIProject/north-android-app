package com.fernandocorreia.khepri.feature.training.domain.model

import com.fernandocorreia.khepri.core.model.AppError

/** The plan being followed, the week it trains, and the other saved plans. */
data class Training(
    /** Null when nothing is followed yet. */
    val plan: Plan?,
    /** This week; null when it could not be read, and the plan's own days stand in for it. */
    val week: Week? = null,
    val otherPlans: List<PlanSummary> = emptyList(),
    /** Saved plans other than the followed one that were read whole, by id. */
    val otherDetails: Map<String, Plan> = emptyMap(),
    /** The version each edited one gave way to. A day opened before an edit still names the old one. */
    val replacedBy: Map<String, String> = emptyMap(),
    val notice: TrainingNotice? = null,
    val isEditing: Boolean = false,
) {
    /** Every plan, the followed one first: what a week can be filled from. */
    val allPlans: List<PlanSummary>
        get() = listOfNotNull(plan?.summary()) + otherPlans

    /** The plan a session is read from. A version since edited is read as the newest; null when not read yet. */
    fun detail(planId: String): Plan? {
        val newest = newest(planId)
        return plan?.takeIf { it.id == newest } ?: otherDetails[newest]
    }

    /**
     * The plan that has a session opened as day [dayIndex] of [planId] on [weekday]. The lists name each plan by its
     * newest version, so an id in none of them has been replaced where [replacedBy] cannot know: on another device, or
     * before the app was last closed. The week says which plan that day trains now, else it is the followed one, the
     * only one that takes edits.
     */
    fun planOf(planId: String, dayIndex: Int, weekday: String?): String {
        val newest = newest(planId)
        val isCurrent = plan?.id == newest || otherPlans.any { it.id == newest }
        val session = week?.sessions?.firstOrNull { it.dayIndex == dayIndex && it.weekday == weekday }
        return if (isCurrent) newest else session?.let { newest(it.planId) } ?: plan?.id ?: newest
    }

    fun isFollowed(planId: String): Boolean = plan?.id == newest(planId)

    /** The week's session for a plan day: the one on [weekday] when the day is trained more than once. */
    fun scheduled(planId: String, dayIndex: Int, weekday: String): WeekSession? {
        val newest = newest(planId)
        val sessions = week?.sessions.orEmpty().filter { newest(it.planId) == newest && it.dayIndex == dayIndex }
        return sessions.firstOrNull { it.weekday == weekday } ?: sessions.firstOrNull()
    }

    private fun newest(planId: String): String = replacedBy.newest(planId)
}

/** Follows the versions from [planId] to the last one. */
fun Map<String, String>.newest(planId: String): String {
    var newest = planId
    while (true) newest = this[newest] ?: return newest
}

/** An edit that made no new version replaces nothing; one that came back to an old version ends there. */
fun Map<String, String>.replacing(old: String, new: String): Map<String, String> =
    if (old == new) this else this - new + (old to new)

/** What the last change left to say. */
sealed interface TrainingNotice {
    /** The plan had changed on another device; the newest is shown, and the change may need doing again. */
    data object ChangedElsewhere : TrainingNotice

    data class Failed(val error: AppError) : TrainingNotice
}
