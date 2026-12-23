package com.fernandocorreia.khepri.feature.checkins.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.checkins.domain.model.Inbox
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxFiling

/** The capture inbox, live: nothing is cached or held. */
interface InboxRepository {
    suspend fun inbox(): Outcome<Inbox>

    /** Saves [text] at once; the coach suggests a place for it in the background. */
    suspend fun add(text: String): Outcome<Unit>

    suspend fun file(id: String, filing: InboxFiling): Outcome<Unit>

    /** Drops an item without filing it. */
    suspend fun dismiss(id: String): Outcome<Unit>
}
