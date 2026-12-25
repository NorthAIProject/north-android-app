package com.fernandocorreia.khepri.feature.progress.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftForecast
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf

/** Forecasts from the person's own history. Nothing is stored. */
interface HorizonRepository {
    suspend fun horizon(whatIf: WhatIf): Outcome<Horizon>

    /** One lift by its key from [horizon]. */
    suspend fun lift(key: String): Outcome<LiftForecast>
}
