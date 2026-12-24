package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentStatus
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.AddFile
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.DeleteDocument
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.FileAdded
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LoadLibrary
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.ReadLibraryAgain
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.SearchLibrary
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the library screen asks of the library. */
class LibraryActions
@Inject
constructor(
    val load: LoadLibrary,
    val search: SearchLibrary,
    val addFile: AddFile,
    val delete: DeleteDocument,
    val readAllAgain: ReadLibraryAgain,
)

/**
 * iOS `KnowledgeScreen`, which also follows a document while the server reads it. The search survives process death.
 */
@HiltViewModel
class KnowledgeViewModel
@Inject
constructor(
    private val library: LibraryActions,
    private val navigator: Navigator,
    private val clock: Clock,
    bus: DataChangeBus,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val held = MutableStateFlow<Cached<Library>?>(null)
    /** Grows with each removal: a read that began before one still has the document. */
    private var removals = 0
    private var searching: Job? = null
    /** A document was opened from here: it may be found gone, or be read, while the page is behind it. */
    private var opened = false
    private val pulls = MutableStateFlow(0)
    private val page = LoadedPage(held, ::read, clock, viewModelScope)
    private val own = MutableStateFlow(KnowledgeUiState(search = LibrarySearch(saved[QUERY] ?: "")))
    private val beingRead =
        combine(held, own) { held, own -> held?.value.pending() + if (own.queued) setOf(EVERYTHING) else emptySet() }
            .whileBeingRead(pulls, again = page::reload, gaveUp = { own.update { it.copy(queued = false) } })
    val state: StateFlow<KnowledgeUiState> =
        combine(own, page.state, beingRead) { own, page, _ -> own.copy(page = page, now = clock.instant()) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                own.value.copy(now = clock.instant()),
            )

    init {
        find()
        viewModelScope.launch {
            bus.reloads(DataScope.Knowledge).collect { reload() }
        }
    }

    fun onEvent(event: KnowledgeEvent) {
        when (event) {
            is KnowledgeEvent.Search -> search(event.query)
            KnowledgeEvent.SearchAgain -> find()
            is KnowledgeEvent.Open -> {
                opened = true
                navigator.push(Route.KnowledgeDocument(event.id, event.title))
            }
            KnowledgeEvent.Shown -> if (opened) reload()
            KnowledgeEvent.WriteNote -> navigator.push(Sheet.WriteNote)
            is KnowledgeEvent.Picked -> add(event.uri)
            KnowledgeEvent.ReadAllAgain -> readAllAgain()
            is KnowledgeEvent.Delete -> delete(event.id)
            KnowledgeEvent.Refresh -> {
                own.update { it.copy(problem = null) }
                pulls.value++
                page.refresh()
            }
            KnowledgeEvent.Back -> navigator.pop()
        }
    }

    private fun reload() {
        opened = false
        page.reload()
        find()
    }

    private suspend fun read(): Outcome<Unit> {
        val before = removals
        return when (val answer = library.load()) {
            is Outcome.Ok -> {
                if (before == removals) held.value = Cached(answer.value, clock.instant())
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }
    }

    private fun search(query: String) {
        saved[QUERY] = query
        own.update {
            it.copy(search = LibrarySearch(query, found = it.search.found.takeIf { query.isNotBlank() }))
        }
        find(DEBOUNCE_MS)
    }

    /** Only the newest search is answered. */
    private fun find(after: Long = 0) {
        searching?.cancel()
        val search = own.value.search
        if (!search.isOn) return
        searching = viewModelScope.launch {
            delay(after)
            val answer = library.search(search.query.trim())
            own.update {
                it.copy(
                    search =
                        when (answer) {
                            is Outcome.Ok -> it.search.copy(found = answer.value, error = null)
                            is Outcome.Err -> it.search.copy(error = answer.error.shown())
                        }
                )
            }
        }
    }

    private fun add(uri: String) {
        if (own.value.uploading) return
        own.update { it.copy(uploading = true, problem = null) }
        viewModelScope.launch {
            val problem =
                when (val added = library.addFile(uri)) {
                    FileAdded.Unreadable -> KnowledgeProblem.Unreadable
                    FileAdded.TooLarge -> KnowledgeProblem.TooLarge
                    is FileAdded.Answered -> added.outcome.refusal()
                }
            own.update { it.copy(uploading = false, problem = problem) }
        }
    }

    private fun readAllAgain() {
        if (own.value.queued) return
        own.update { it.copy(queued = true, problem = null) }
        viewModelScope.launch {
            val problem = library.readAllAgain().refusal()
            if (problem != null) own.update { it.copy(queued = false, problem = problem) }
        }
    }

    private fun delete(id: String) {
        if (id in own.value.removing) return
        own.update { it.copy(removing = it.removing + id, problem = null) }
        viewModelScope.launch {
            val answer = library.delete(id)
            // One that is gone already is what was asked for.
            val gone = answer is Outcome.Ok || (answer as? Outcome.Err)?.error is AppError.NotFound
            if (gone) {
                removals++
                held.update { it?.copy(value = it.value.without(id)) }
                page.reload()
            }
            own.update { it.copy(removing = it.removing - id, problem = if (gone) null else answer.refusal()) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val DEBOUNCE_MS = 300L
        const val QUERY = "knowledge-query"
        /** Stands for the whole library among the ids still to be read. */
        const val EVERYTHING = ""
    }
}

private fun Library?.pending(): Set<String> =
    this?.documents.orEmpty().filter { it.status == DocumentStatus.Pending }.map { it.id }.toSet()

private fun Outcome<Unit>.refusal(): KnowledgeProblem? =
    (this as? Outcome.Err)?.error?.shown()?.let(KnowledgeProblem::Refused)
