package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.TrainingStatsLiftDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsRepRecordsDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsStrengthDto
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftHistory
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftStatus
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecord
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecords
import com.fernandocorreia.khepri.feature.progress.domain.model.StrengthStats

internal fun TrainingStatsStrengthDto.toStrengthStats(): StrengthStats =
    StrengthStats(
        range = range.toStatsRange(),
        units = units.toStatsUnits(),
        lifts = lifts.map { it.toLiftHistory() },
        revisions = revisions.toRevisions(),
    )

private fun TrainingStatsLiftDto.toLiftHistory(): LiftHistory =
    LiftHistory(
        key = key,
        name = name,
        slug = slug,
        status = status.toLiftStatus(),
        statusText = statusText,
        sessionsSinceRecord = exposuresSincePr,
        slopePctPerWeek = slopePctPerWeek,
        state = state.toStatsState(),
        needs = needs.toNeeds(),
        points = points.map { LiftPoint(it.date, it.e1rmKg, it.pr) },
        read = read,
    )

private fun String.toLiftStatus(): LiftStatus =
    when (this) {
        "progressing" -> LiftStatus.Progressing
        "holding" -> LiftStatus.Holding
        "plateau" -> LiftStatus.Plateau
        "sliding" -> LiftStatus.Sliding
        "insufficient" -> LiftStatus.Insufficient
        else -> LiftStatus.Other
    }

internal fun TrainingStatsRepRecordsDto.toRepRecords(): RepRecords =
    RepRecords(
        units = units.toStatsUnits(),
        key = key,
        name = name,
        rows = rows.map { RepRecord(it.reps, it.weightKg, it.date) },
    )
