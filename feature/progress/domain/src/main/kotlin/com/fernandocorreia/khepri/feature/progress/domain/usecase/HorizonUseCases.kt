package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftForecast
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf
import com.fernandocorreia.khepri.feature.progress.domain.repository.HorizonRepository
import javax.inject.Inject

class LoadHorizon @Inject constructor(private val repository: HorizonRepository) {
    suspend operator fun invoke(whatIf: WhatIf): Outcome<Horizon> = repository.horizon(whatIf)
}

class LoadLiftForecast @Inject constructor(private val repository: HorizonRepository) {
    suspend operator fun invoke(key: String): Outcome<LiftForecast> = repository.lift(key)
}
