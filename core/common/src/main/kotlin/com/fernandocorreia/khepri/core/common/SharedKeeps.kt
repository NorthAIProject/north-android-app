package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.Outcome

/**
 * The library the coach draws on, for what is kept from outside its own screen. Answered by the wellbeing feature's
 * data.
 */
public fun interface KnowledgeNotes {
    /** Finishes also when the caller goes away. Never retried. */
    public suspend fun add(title: String, body: String): Outcome<Unit>
}

/** The capture inbox, for what another app shared. Answered by the check-ins feature's data. */
public fun interface SharedToInbox {
    /** Finishes also when the caller goes away. Never retried. The server refuses more than 4000 characters. */
    public suspend fun add(text: String): Outcome<Unit>
}
