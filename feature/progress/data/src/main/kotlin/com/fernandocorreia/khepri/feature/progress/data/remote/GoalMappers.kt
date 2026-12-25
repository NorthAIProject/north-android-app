package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.GoalDetailDto
import com.fernandocorreia.khepri.core.api.model.GoalRequestDto
import com.fernandocorreia.khepri.core.api.model.GoalSummaryDto
import com.fernandocorreia.khepri.core.api.model.MilestoneDto
import com.fernandocorreia.khepri.feature.progress.domain.model.Goal
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalMilestone
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalNote
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalStatus
import java.time.LocalDate
import java.time.format.DateTimeParseException

internal fun GoalSummaryDto.toGoal() =
    Goal(id, title, category, status.value.toGoalStatus(), targetDate.toDay(), milestoneDone, milestoneTotal)

internal fun GoalDetailDto.toGoalDetail() =
    GoalDetail(
        Goal(id, title, category, status.value.toGoalStatus(), targetDate.toDay(), milestoneDone, milestoneTotal),
        motivation,
        success,
        milestones.map {
            GoalMilestone(it.id, it.title, it.status == MilestoneDto.Status.COMPLETED, it.targetDate.toDay())
        },
        updates.map { GoalNote(it.id, it.note, it.progress, it.createdAt) },
    )

/** A deadline travels as a calendar day; none is left out. */
internal fun GoalDraft.toRequest() = GoalRequestDto(title, motivation, success, category, due?.toString())

internal val GoalStatus.wire: String
    get() = name.lowercase()

private fun String.toGoalStatus(): GoalStatus =
    GoalStatus.entries.firstOrNull { it != GoalStatus.Other && it.wire == this } ?: GoalStatus.Other

/** A day that cannot be read is no day: iOS drops it too. */
private fun String?.toDay(): LocalDate? =
    try {
        this?.let(LocalDate::parse)
    } catch (expected: DateTimeParseException) {
        null
    }
