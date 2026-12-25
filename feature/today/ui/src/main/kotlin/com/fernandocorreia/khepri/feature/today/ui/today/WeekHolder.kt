package com.fernandocorreia.khepri.feature.today.ui.today

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.YourWeek
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadYourWeek
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The "Your week" card's numbers, held by the screen only; a failed read keeps them. The slowest read of Today for one
 * card, so no refresh waits for it.
 */
internal class WeekHolder(private val load: LoadYourWeek, private val scope: CoroutineScope) {
    private val mutable = MutableStateFlow<YourWeek?>(null)
    val state: StateFlow<YourWeek?> = mutable.asStateFlow()
    private var reading: Job? = null

    fun refresh() {
        reading?.cancel()
        reading = scope.launch { (load() as? Outcome.Ok)?.let { mutable.value = it.value } }
    }
}
