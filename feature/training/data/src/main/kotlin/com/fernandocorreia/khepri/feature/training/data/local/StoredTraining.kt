package com.fernandocorreia.khepri.feature.training.data.local

import com.fernandocorreia.khepri.core.api.model.PlanDetailDto
import com.fernandocorreia.khepri.core.api.model.PlanSummaryDto
import com.fernandocorreia.khepri.core.api.model.TrainingWeekDto
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.feature.training.data.remote.toPlan
import com.fernandocorreia.khepri.feature.training.data.remote.toSummary
import com.fernandocorreia.khepri.feature.training.data.remote.toWeek
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import kotlinx.serialization.Serializable

/** The plan, the others and the week in one row, so what is painted first is never two different plans' halves. */
@Serializable
internal data class StoredTraining(
    val plan: PlanDetailDto? = null,
    val others: List<PlanSummaryDto> = emptyList(),
    val week: TrainingWeekDto? = null,
) {
    fun toTraining(): Training = Training(plan?.toPlan(), week?.toWeek(), others.map { it.toSummary() })

    companion object {
        /** Mapped once on the way through, so a row this build cannot show counts as nothing stored. */
        val SNAPSHOT: Snapshot<StoredTraining, StoredTraining> =
            Snapshot("training", serializer()) { it.also(StoredTraining::toTraining) }
    }
}
