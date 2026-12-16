package com.fernandocorreia.khepri.feature.coach.domain.repository

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.Attachment
import com.fernandocorreia.khepri.feature.coach.domain.model.ChatMessage
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.PickedFile
import kotlinx.coroutines.flow.Flow

/**
 * The coach's conversations. The list and the newest page of each opened thread are stored per account (cache first,
 * then refreshed); older pages, replies and everything else are live. Replies stream and are never retried.
 */
interface CoachRepository {
    /** The stored list (or null), then every refresh; a failed refresh keeps it and sets its `refreshError`. */
    val conversations: Flow<Cached<List<ConversationSummary>>?>

    /** Also drops stored threads no longer in the list. */
    suspend fun refreshConversations(): Outcome<Unit>

    /** The newest page of [id] as last fetched by [conversation] (or null), then every later fetch of it. */
    fun thread(id: String): Flow<Cached<ConversationDetail>?>

    suspend fun start(kind: ConversationKind): Outcome<ConversationSummary>

    /** A page of [id]: the newest when [before] is null (stored for [thread]), else the one before that cursor. */
    suspend fun conversation(id: String, before: String? = null): Outcome<ConversationDetail>

    /** Deletes [id], then refreshes the list. */
    suspend fun delete(id: String): Outcome<Unit>

    /** Cold. Sends [text] (empty with an attachment) and streams the reply; fails with `CoachStreamException`. */
    fun reply(id: String, text: String, mediaId: String?): Flow<CoachEvent>

    /** Cold. Streams the reply owed after an approval was answered; a 409 fails with `AppError.Conflict`. */
    fun resume(id: String): Flow<CoachEvent>

    /** Allow or Not Now. An approved call runs inside this request, for minutes on a new plan. */
    suspend fun decide(id: String, messageId: String, approve: Boolean): Outcome<Unit>

    /** Rates a reply; null clears the rating. Answers the stored message. */
    suspend fun rate(id: String, messageId: String, helpful: Boolean?): Outcome<ChatMessage>

    suspend fun upload(id: String, file: PickedFile): Outcome<Attachment>
}
