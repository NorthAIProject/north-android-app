package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.InsightsHealthDto
import com.fernandocorreia.khepri.core.api.model.InsightsRecoveryDto
import com.fernandocorreia.khepri.core.api.model.InsightsUsualRangeDto
import com.fernandocorreia.khepri.feature.progress.domain.model.HealthMetric
import com.fernandocorreia.khepri.feature.progress.domain.model.Recovery
import com.fernandocorreia.khepri.feature.progress.domain.model.RecoverySignal
import com.fernandocorreia.khepri.feature.progress.domain.model.UsualState

internal fun InsightsHealthDto.toHealthMetrics(): List<HealthMetric> = metrics.map {
    HealthMetric(it.key, it.label, it.latest, it.recent, it.usual?.toUsualState())
}

private fun InsightsUsualRangeDto.toUsualState(): UsualState? =
    when (state) {
        "above" -> UsualState.Above
        "below" -> UsualState.Below
        "usual" -> UsualState.Usual
        else -> null
    }

/** Null without enough fresh readings, so there is no section rather than an empty one. */
internal fun InsightsRecoveryDto.toRecovery(): Recovery? =
    if (!hasData) null
    else
        Recovery(
            points = points,
            label = label,
            isStrained = verdict in STRAINED,
            signals = signals.map { RecoverySignal(it.key, it.label, it.latest, it.usual.toUsualState()) },
        )

private val STRAINED = setOf("uneven", "low")
