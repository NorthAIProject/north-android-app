package com.fernandocorreia.khepri.feature.today.ui

import com.fernandocorreia.khepri.core.common.FitnessReader
import com.fernandocorreia.khepri.core.common.FitnessSource
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.Outcome
import java.time.Clock
import java.time.LocalDate

/** A phone without a health store until [isAvailable]. */
class FakeFitness : FitnessSource {
    override var isAvailable = false
    var answer: Outcome<FitnessSnapshot> = Outcome.Ok(FitnessSnapshot())
    val asked = mutableListOf<LocalDate>()

    override suspend fun read(today: LocalDate): Outcome<FitnessSnapshot> {
        asked += today
        return answer
    }

    fun reader(clock: Clock) = FitnessReader(this, clock)
}
