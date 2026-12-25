package com.fernandocorreia.khepri.feature.progress.ui.horizon

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftForecast
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf
import com.fernandocorreia.khepri.feature.progress.domain.repository.HorizonRepository
import kotlinx.coroutines.CompletableDeferred

/** Answers each what-if with a forecast that carries it, after its gate when one is set. */
class FakeHorizon : HorizonRepository {
    var refusal: Outcome.Err? = null
    var liftResult: Outcome<LiftForecast> = Outcome.Ok(previewLift.lift)
    var days = previewHorizon.days
    val asked = mutableListOf<WhatIf>()
    val lifts = mutableListOf<String>()
    val gates = mutableMapOf<WhatIf, CompletableDeferred<Unit>>()

    override suspend fun horizon(whatIf: WhatIf): Outcome<Horizon> {
        asked += whatIf
        gates[whatIf]?.await()
        return refusal ?: Outcome.Ok(previewHorizon.copy(whatIf = whatIf, days = days))
    }

    override suspend fun lift(key: String): Outcome<LiftForecast> {
        lifts += key
        return liftResult
    }
}
