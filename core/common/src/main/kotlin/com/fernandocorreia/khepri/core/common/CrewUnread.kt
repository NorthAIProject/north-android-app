package com.fernandocorreia.khepri.core.common

import kotlinx.coroutines.flow.StateFlow

/** Crew messages nobody has read here yet: [total] over all crews, and [byCrew] by the crew's id in lower case. */
public data class UnreadCounts(val total: Int = 0, val byCrew: Map<String, Int> = emptyMap()) {
    public fun of(crewId: String): Int = byCrew[crewId.lowercase()] ?: 0

    public fun without(crewId: String): UnreadCounts =
        UnreadCounts((total - of(crewId)).coerceAtLeast(0), byCrew - crewId.lowercase())
}

/**
 * The badges on the More tab, More's Crews row and each crew. The server is their only source; the crews feature binds
 * it, and nobody signed in has none.
 */
public interface CrewUnread {
    public val counts: StateFlow<UnreadCounts>

    /** Asks the server again, whatever becomes of the screen that wanted it. A failure keeps the counts. */
    public fun refresh()
}
