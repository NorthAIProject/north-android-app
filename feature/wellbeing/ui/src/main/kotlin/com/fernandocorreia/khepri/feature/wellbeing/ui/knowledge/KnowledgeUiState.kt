package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.SearchHit
import java.time.Instant

/** [queued]: the whole library was asked to be read again, and the server has not got to it yet. */
data class KnowledgeUiState(
    val page: PageState<Library> = PageState(),
    val search: LibrarySearch = LibrarySearch(),
    val uploading: Boolean = false,
    val queued: Boolean = false,
    val removing: Set<String> = emptySet(),
    val problem: KnowledgeProblem? = null,
    val now: Instant = Instant.EPOCH,
) {
    /** There is nothing to search in an empty library. */
    val canSearch: Boolean
        get() {
            val library = (page.content as? Loadable.Content)?.value
            return search.isOn || library?.documents?.isNotEmpty() == true
        }
}

/** [found] is null until the first answer, and then the last answer while a newer one is on its way. */
data class LibrarySearch(
    val query: String = "",
    val found: List<SearchHit>? = null,
    val error: AppError? = null,
) {
    val isOn: Boolean
        get() = query.isNotBlank()
}

/** Why the last thing asked for did not happen. */
sealed interface KnowledgeProblem {
    data object Unreadable : KnowledgeProblem

    data object TooLarge : KnowledgeProblem

    data class Refused(val error: AppError) : KnowledgeProblem
}

sealed interface KnowledgeEvent {
    data class Search(val query: String) : KnowledgeEvent

    data object SearchAgain : KnowledgeEvent

    data class Open(val id: String, val title: String) : KnowledgeEvent

    /** The page is in front, for the first time or again. */
    data object Shown : KnowledgeEvent

    data object WriteNote : KnowledgeEvent

    data class Picked(val uri: String) : KnowledgeEvent

    data object ReadAllAgain : KnowledgeEvent

    data class Delete(val id: String) : KnowledgeEvent

    data object Refresh : KnowledgeEvent

    data object Back : KnowledgeEvent
}
