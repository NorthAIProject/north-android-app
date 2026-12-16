package com.fernandocorreia.khepri.feature.coach.data.remote

import com.fernandocorreia.khepri.core.api.model.DecisionCalibrationDto
import com.fernandocorreia.khepri.core.api.model.DecisionDto
import com.fernandocorreia.khepri.core.api.model.DecisionInputDto
import com.fernandocorreia.khepri.feature.coach.domain.model.Decision
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionCalibration
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionDraft
import com.fernandocorreia.khepri.feature.coach.domain.model.DecisionHeld

// A value this build does not know reads as not looked back on.
internal fun DecisionDto.toDecision(): Decision =
    Decision(
        id = id,
        title = title,
        options = options,
        rationale = rationale,
        outcome = outcome,
        decidedAt = decidedAt,
        held =
            when (held) {
                DecisionDto.Held.YES -> DecisionHeld.Yes
                DecisionDto.Held.PARTLY -> DecisionHeld.Partly
                DecisionDto.Held.NO -> DecisionHeld.No
                DecisionDto.Held.UNKNOWN,
                null -> null
            },
    )

internal fun DecisionCalibrationDto.toCalibration(): DecisionCalibration = DecisionCalibration(yes, partly, no)

internal fun DecisionDraft.toInput(): DecisionInputDto =
    DecisionInputDto(
        title = title.trim(),
        options = options.trim(),
        rationale = rationale.trim(),
        outcome = outcome.trim(),
        held =
            when (held) {
                DecisionHeld.Yes -> DecisionInputDto.Held.YES
                DecisionHeld.Partly -> DecisionInputDto.Held.PARTLY
                DecisionHeld.No -> DecisionInputDto.Held.NO
                null -> DecisionInputDto.Held.EMPTY
            },
    )
