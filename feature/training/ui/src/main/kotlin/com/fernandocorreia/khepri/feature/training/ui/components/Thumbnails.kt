package com.fernandocorreia.khepri.feature.training.ui.components

import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.model.Outcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** The drawings of the exercises a list shows, by slug, read a few at a time as rows ask for them. */
internal class Thumbnails(private val catalog: ExerciseCatalog, private val scope: CoroutineScope) {
    private val mutable = MutableStateFlow(emptyMap<String, ExerciseArtwork>())
    private val asked = mutableSetOf<String>()
    private val turns = Semaphore(AT_ONCE)

    val drawn: StateFlow<Map<String, ExerciseArtwork>> = mutable.asStateFlow()

    /** Call on the main thread. One that failed is asked for again the next time its row appears. */
    fun want(slug: String) {
        if (!asked.add(slug)) return
        scope.launch {
            when (val answer = turns.withPermit { catalog.exercise(slug) }) {
                is Outcome.Ok -> answer.value.art?.let { art -> mutable.update { it + (slug to art) } }
                is Outcome.Err -> asked -= slug
            }
        }
    }

    private companion object {
        const val AT_ONCE = 4
    }
}
