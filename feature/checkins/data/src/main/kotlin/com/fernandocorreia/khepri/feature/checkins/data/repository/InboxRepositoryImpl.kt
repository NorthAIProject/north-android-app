package com.fernandocorreia.khepri.feature.checkins.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.InboxApi
import com.fernandocorreia.khepri.core.api.model.AddToInboxRequestDto
import com.fernandocorreia.khepri.core.api.model.FileInboxItemRequestDto
import com.fernandocorreia.khepri.core.api.model.InboxDto
import com.fernandocorreia.khepri.core.api.model.InboxSuggestionDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.checkins.domain.model.Inbox
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxFiling
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxItem
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxSuggestion
import com.fernandocorreia.khepri.feature.checkins.domain.repository.InboxRepository
import javax.inject.Inject

/** iOS `InboxService`. */
internal class InboxRepositoryImpl @Inject constructor(private val api: InboxApi) : InboxRepository {
    override suspend fun inbox(): Outcome<Inbox> = apiCall(map = { it.toInbox() }) { api.listInbox() }

    override suspend fun add(text: String): Outcome<Unit> =
        apiCall(map = {}) { api.addToInbox(AddToInboxRequestDto(text, AddToInboxRequestDto.Source.APP)) }

    override suspend fun file(id: String, filing: InboxFiling): Outcome<Unit> =
        apiCall(map = {}) { api.fileInboxItem(id, filing.toRequest()) }

    override suspend fun dismiss(id: String): Outcome<Unit> = apiCallUnit { api.dismissInboxItem(id) }

    private fun InboxFiling.toRequest(): FileInboxItemRequestDto =
        when (this) {
            is InboxFiling.Goal -> FileInboxItemRequestDto(FileInboxItemRequestDto.Destination.GOAL_NOTE, goalId = id)
            is InboxFiling.Knowledge ->
                FileInboxItemRequestDto(FileInboxItemRequestDto.Destination.KNOWLEDGE, title = title)
            InboxFiling.Journal -> FileInboxItemRequestDto(FileInboxItemRequestDto.Destination.JOURNAL)
        }

    private fun InboxDto.toInbox() =
        Inbox(
            items.map { item ->
                InboxItem(item.id, item.text, item.suggestion?.let { InboxSuggestion(it.toFiling(), it.why) })
            },
            open,
        )

    /** A note on a goal that names none cannot be filed, so it is no place either. */
    private fun InboxSuggestionDto.toFiling(): InboxFiling? =
        when (destination) {
            InboxSuggestionDto.Destination.GOAL_NOTE -> goalId?.let { InboxFiling.Goal(it, goalTitle) }
            InboxSuggestionDto.Destination.KNOWLEDGE -> InboxFiling.Knowledge(title)
            InboxSuggestionDto.Destination.JOURNAL -> InboxFiling.Journal
            InboxSuggestionDto.Destination.UNKNOWN -> null
        }
}
