package com.fernandocorreia.khepri.feature.progress.ui.page

import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.feature.progress.ui.block.BlockLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/**
 * When the [blocks] of an Insights page ask again: on appear, on pull, and after a write anywhere the server scores or
 * counts, since that makes a running answer old.
 */
internal class PageLoads(
    private val scope: CoroutineScope,
    bus: DataChangeBus,
    private val blocks: () -> List<BlockLoader<*>>,
) {
    private val mutablePulling = MutableStateFlow(false)
    val pulling: StateFlow<Boolean> = mutablePulling.asStateFlow()

    init {
        scope.launch {
            bus.reloads(
                    DataScope.Day,
                    DataScope.Training,
                    DataScope.Nutrition,
                    DataScope.Goals,
                    DataScope.Journal,
                    DataScope.Profile,
                )
                .collect { load(restart = true) }
        }
    }

    fun load(restart: Boolean = false): List<Job> = blocks().map { it.load(restart) }

    fun pull() {
        if (pulling.value) return
        mutablePulling.value = true
        scope.launch {
            load().joinAll()
            mutablePulling.value = false
        }
    }
}
