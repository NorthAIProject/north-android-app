package com.fernandocorreia.khepri.feature.crews.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.MessagePage
import com.fernandocorreia.khepri.feature.crews.domain.model.NewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.domain.model.ReportReason

/** Where a run of messages begins: at the newest, [Before] a `seq` for history, or [After] one to catch up. */
sealed interface PageCursor {
    data object Newest : PageCursor

    data class Before(val seq: Long) : PageCursor

    data class After(val seq: Long) : PageCursor
}

/** A channel's messages. One you may not see (hidden, reported by you, by somebody blocked) is not found. */
@Suppress("TooManyFunctions") // One for each thing a message can have done to it.
interface CrewMessagesRepository {
    /** The newest page as it was last read; null when it never was. */
    suspend fun stored(crewId: String, channelId: String): MessagePage?

    suspend fun page(crewId: String, channelId: String, cursor: PageCursor): Outcome<MessagePage>

    suspend fun message(crewId: String, id: String): Outcome<CrewMessage>

    /** Newest pin first. */
    suspend fun pins(crewId: String, channelId: String): Outcome<List<CrewMessage>>

    /** Safe to repeat. Refused with [TERMS_REQUIRED] until the crew rules are accepted. */
    suspend fun send(crewId: String, channelId: String, message: NewMessage): Outcome<CrewMessage>

    suspend fun edit(crewId: String, id: String, body: String): Outcome<CrewMessage>

    suspend fun delete(crewId: String, id: String): Outcome<Unit>

    suspend fun react(crewId: String, id: String, reaction: Reaction, on: Boolean): Outcome<Unit>

    suspend fun pin(crewId: String, id: String, on: Boolean): Outcome<Unit>

    suspend fun report(crewId: String, id: String, reason: ReportReason, note: String?): Outcome<Unit>

    /** Never moves back. */
    suspend fun markRead(crewId: String, channelId: String, seq: Long): Outcome<Unit>

    suspend fun acceptTerms(): Outcome<Unit>

    companion object {
        const val TERMS_REQUIRED: String = "terms_required"
    }
}
