package com.fernandocorreia.khepri.feature.today.ui

import com.fernandocorreia.khepri.core.common.FitnessReader
import com.fernandocorreia.khepri.core.common.FitnessSource
import com.fernandocorreia.khepri.core.common.FitnessSpan
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.Outcome
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred

/** A phone without a health store until [isAvailable]. */
class FakeFitness : FitnessSource {
    override var isAvailable = false
    var answer: Outcome<FitnessSnapshot> = Outcome.Ok(FitnessSnapshot())
    var gate: CompletableDeferred<Unit>? = null
    val asked = mutableListOf<LocalDate>()

    override suspend fun read(today: LocalDate, span: FitnessSpan): Outcome<FitnessSnapshot> {
        check(span == FitnessSpan.Week) { "the card shows one week" }
        asked += today
        gate?.await()
        return answer
    }

    fun reader(clock: Clock) = FitnessReader(this, clock)
}
