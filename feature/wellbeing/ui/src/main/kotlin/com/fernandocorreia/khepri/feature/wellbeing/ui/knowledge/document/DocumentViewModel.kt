package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LoadedPage
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownHeading
import com.fernandocorreia.khepri.core.ui.markdown.outline
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentStatus
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryDocument
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LoadDocument
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.ReadDocumentAgain
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.whileBeingRead
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** [queued]: it was asked to be read again, and the server has not got to it yet. */
data class DocumentUiState(
    val title: String,
    val page: PageState<ReadableDocument> = PageState(),
    val queued: Boolean = false,
    val error: AppError? = null,
    val now: Instant = Instant.EPOCH,
)

/** A document and its text, ready to draw. */
data class ReadableDocument(val document: LibraryDocument, val pieces: List<TextPiece>) {
    /** Empty for one heading: there is nowhere to jump to. */
    val contents: List<MarkdownHeading> = pieces.map { it.block }.outline().takeIf { it.size > 1 }.orEmpty()
}

sealed interface DocumentEvent {
    data object ReadAgain : DocumentEvent

    data object Refresh : DocumentEvent

    data object Back : DocumentEvent
}

/** iOS `DocumentTextView`, which also shows the text as soon as the server has read it. */
@HiltViewModel(assistedFactory = DocumentViewModel.Factory::class)
class DocumentViewModel
@AssistedInject
constructor(
    @Assisted private val route: Route.KnowledgeDocument,
    private val load: LoadDocument,
    private val readAgain: ReadDocumentAgain,
    private val navigator: Navigator,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {
    private val held = MutableStateFlow<Cached<ReadableDocument>?>(null)
    private val page = LoadedPage(held, ::read, clock, viewModelScope)
    private val own = MutableStateFlow(DocumentUiState(route.title))
    private val pulls = MutableStateFlow(0)
    private val beingRead =
        combine(held, own) { held, own -> if (held.isAwaited(own.queued)) setOf(route.id) else emptySet() }
            .whileBeingRead(pulls, again = page::reload, gaveUp = { own.update { it.copy(queued = false) } })
    val state: StateFlow<DocumentUiState> =
        combine(own, page.state, beingRead) { own, page, _ -> own.copy(page = page, now = clock.instant()) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                own.value.copy(now = clock.instant()),
            )

    fun onEvent(event: DocumentEvent) {
        when (event) {
            DocumentEvent.ReadAgain -> askAgain()
            DocumentEvent.Refresh -> {
                pulls.value++
                page.refresh()
            }
            DocumentEvent.Back -> navigator.pop()
        }
    }

    private suspend fun read(): Outcome<Unit> =
        when (val answer = load(route.id)) {
            is Outcome.Ok -> {
                val document = answer.value.document
                val readable = withContext(dispatchers.default) { ReadableDocument(document, answer.value.pieces()) }
                // The server has got to it, whether or not it could read it this time.
                if (document.readAt != held.value?.value?.document?.readAt) own.update { it.copy(queued = false) }
                held.value = Cached(readable, clock.instant())
                Outcome.Ok(Unit)
            }
            is Outcome.Err -> answer
        }

    private fun askAgain() {
        if (own.value.queued) return
        own.update { it.copy(queued = true, error = null) }
        viewModelScope.launch {
            val answer = readAgain(route.id)
            if (answer is Outcome.Err) own.update { it.copy(queued = false, error = answer.error.shown()) }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Route.KnowledgeDocument): DocumentViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** The server does not call a failed document pending while it is [queued] to be read again. */
private fun Cached<ReadableDocument>?.isAwaited(queued: Boolean): Boolean =
    when (this?.value?.document?.status) {
        DocumentStatus.Pending -> true
        DocumentStatus.Failed -> queued
        DocumentStatus.Ready,
        null -> false
    }
