package com.fernandocorreia.khepri.feature.today.ui.today

import com.fernandocorreia.khepri.core.common.FitnessReader
import com.fernandocorreia.khepri.core.common.FitnessReading
import com.fernandocorreia.khepri.core.common.FitnessSpan
import com.fernandocorreia.khepri.core.model.Outcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The movement the fitness week card draws, held by the screen only. Null where there is nothing to read from;
 * otherwise empty until it is read, since the card is the way to Fitness, which says why a read failed. A failed read
 * keeps what is there, and no refresh waits for one.
 */
internal class FitnessHolder(private val reader: FitnessReader, private val scope: CoroutineScope) {
    private val mutable = MutableStateFlow<FitnessReading?>(null)
    val state: StateFlow<FitnessReading?> = mutable.asStateFlow()
    private var reading: Job? = null

    fun refresh() {
        if (!reader.isAvailable) return
        mutable.compareAndSet(null, reader.nothing)
        reading?.cancel()
        reading = scope.launch { (reader.read(FitnessSpan.Week) as? Outcome.Ok)?.let { mutable.value = it.value } }
    }
}
