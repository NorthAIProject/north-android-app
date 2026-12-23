package com.fernandocorreia.khepri.feature.training.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.Staleness
import com.fernandocorreia.khepri.core.ui.staleness
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveLibrary
import com.fernandocorreia.khepri.feature.training.domain.usecase.RefreshLibrary
import com.fernandocorreia.khepri.feature.training.domain.usecase.SearchExercises
import com.fernandocorreia.khepri.feature.training.ui.components.Thumbnails
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Where the library stands: a page of its own, or a sheet over what asked for one [muscle]. */
data class LibraryTarget(val route: Route, val muscle: String?) {
    constructor(route: Route.ExerciseLibrary) : this(route, route.muscle)

    constructor(route: Sheet.Muscle) : this(route, route.id)
}

data class LibraryUiState(
    val isSheet: Boolean = false,
    val query: String = "",
    val muscle: String? = null,
    /** What the last finished look found; null before there is one. It stays while the next one runs. */
    val listed: List<ExerciseListing>? = null,
    val error: AppError? = null,
    /** Set when the first page is the one kept from another time. */
    val stale: Staleness? = null,
    val art: Map<String, ExerciseArtwork> = emptyMap(),
) {
    /** Nothing narrows the library, so it is its first page, which is kept. */
    val isWhole: Boolean
        get() = query.isBlank() && muscle == null

    companion object {
        /** The catalog's muscle keys, which is what the server filters by, in iOS's order. */
        val MUSCLES =
            listOf(
                "chest",
                "delts",
                "traps",
                "lats",
                "rhomboids",
                "erectors",
                "biceps",
                "triceps",
                "forearms",
                "abs",
                "glutes",
                "quads",
                "hamstrings",
                "adductors",
                "calves",
            )
    }
}

sealed interface LibraryEvent {
    data class Search(val query: String) : LibraryEvent

    /** One muscle, or all of them. */
    data class Filter(val muscle: String?) : LibraryEvent

    data class Open(val slug: String) : LibraryEvent

    data class WantArt(val slug: String) : LibraryEvent

    data object Retry : LibraryEvent

    data object Close : LibraryEvent
}

/** iOS `ExerciseLibrary`: everything, to browse or to look something up in. */
@HiltViewModel(assistedFactory = LibraryViewModel.Factory::class)
class LibraryViewModel
@AssistedInject
constructor(
    @Assisted private val target: LibraryTarget,
    observe: ObserveLibrary,
    private val refresh: RefreshLibrary,
    private val search: SearchExercises,
    private val navigator: Navigator,
    private val clock: Clock,
    private val saved: SavedStateHandle,
    catalog: ExerciseCatalog,
) : ViewModel() {
    private val thumbnails = Thumbnails(catalog, viewModelScope)
    private val asked =
        MutableStateFlow(
            LibraryUiState(
                isSheet = target.route is Sheet,
                query = saved[QUERY] ?: "",
                muscle = if (MUSCLE in saved) saved[MUSCLE] else target.muscle,
            )
        )
    private var looking: Job? = null

    val state: StateFlow<LibraryUiState> =
        combine(asked, observe(), thumbnails.drawn) { asked, kept, art -> asked.with(kept).copy(art = art) }
            .onStart { look(waitMs = 0) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), asked.value)

    fun onEvent(event: LibraryEvent) {
        when (event) {
            is LibraryEvent.Search -> narrow(event.query, asked.value.muscle, SEARCH_DELAY_MS)
            is LibraryEvent.Filter -> narrow(asked.value.query, event.muscle, waitMs = 0)
            is LibraryEvent.Open -> navigator.push(Sheet.Exercise(event.slug))
            is LibraryEvent.WantArt -> thumbnails.want(event.slug)
            LibraryEvent.Retry -> look(waitMs = 0)
            LibraryEvent.Close -> navigator.close(target.route)
        }
    }

    private fun narrow(query: String, muscle: String?, waitMs: Long) {
        saved[QUERY] = query
        saved[MUSCLE] = muscle
        val shown = state.value.listed
        asked.update { it.copy(query = query, muscle = muscle, listed = shown, error = null) }
        look(waitMs)
    }

    private fun look(waitMs: Long) {
        looking?.cancel()
        looking = viewModelScope.launch {
            delay(waitMs)
            val wanted = asked.value
            val found = if (wanted.isWhole) null else search(wanted.query, wanted.muscle)
            val outcome = found ?: refresh()
            asked.update {
                when (outcome) {
                    is Outcome.Ok -> it.copy(listed = (found as? Outcome.Ok)?.value ?: it.listed, error = null)
                    is Outcome.Err -> it.copy(error = outcome.error)
                }
            }
        }
    }

    /** With nothing to narrow it, the library is the page that is kept, and an error only says that page is old. */
    private fun LibraryUiState.with(kept: Cached<List<ExerciseListing>>?): LibraryUiState {
        if (!isWhole || kept == null) return this
        val failed = error?.takeUnless { it is AppError.Storage || it is AppError.SignedOut }
        return copy(listed = kept.value, error = null, stale = failed?.let { staleness(it, kept.fetchedAt, clock) })
    }

    @AssistedFactory
    interface Factory {
        fun create(target: LibraryTarget): LibraryViewModel
    }

    internal companion object {
        const val SEARCH_DELAY_MS = 250L
        const val STOP_TIMEOUT_MS = 5_000L
        private const val QUERY = "query"
        private const val MUSCLE = "muscle"
    }
}
