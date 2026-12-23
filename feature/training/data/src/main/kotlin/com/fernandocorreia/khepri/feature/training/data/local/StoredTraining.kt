package com.fernandocorreia.khepri.feature.training.data.local

import com.fernandocorreia.khepri.core.api.model.PlanDetailDto
import com.fernandocorreia.khepri.core.api.model.PlanSummaryDto
import com.fernandocorreia.khepri.core.api.model.TrainingWeekDto
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.feature.training.data.remote.toPlan
import com.fernandocorreia.khepri.feature.training.data.remote.toSummary
import com.fernandocorreia.khepri.feature.training.data.remote.toWeek
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** The plan, the others and the week in one row, so what is painted first is never two different plans' halves. */
@Serializable
internal data class StoredTraining(
    val plan: PlanDetailDto? = null,
    val others: List<PlanSummaryDto> = emptyList(),
    val week: TrainingWeekDto? = null,
) {
    /** As it stands on [today]: a week that is over is not this week. */
    fun on(today: LocalDate): StoredTraining = if (week?.covers(today) == false) copy(week = null) else this

    /** [plan] in the place of [version], in the week too, which names its plans by version. */
    fun edited(version: String, plan: PlanDetailDto): StoredTraining {
        val days = week?.days?.map { if (it.planId == version) it.copy(planId = plan.id) else it }
        return copy(plan = plan, week = days?.let { week.copy(days = it) })
    }

    fun toTraining(): Training = Training(plan?.toPlan(), week?.toWeek(), others.map { it.toSummary() })

    companion object {
        /** Mapped once on the way through, so a row this build cannot show counts as nothing stored. */
        val SNAPSHOT: Snapshot<StoredTraining, StoredTraining> =
            Snapshot("training", serializer()) { it.also(StoredTraining::toTraining) }
    }
}

internal fun TrainingWeekDto.covers(today: LocalDate): Boolean = today >= weekStart && today < weekStart.plusWeeks(1)
