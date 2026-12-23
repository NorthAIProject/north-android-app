package com.fernandocorreia.khepri.feature.checkins.domain.model

/** What waits to be filed, newest first. [open] counts all of it, which can be more than [items] lists. */
data class Inbox(val items: List<InboxItem>, val open: Int) {
    fun without(id: String): Inbox {
        val left = items.filter { it.id != id }
        return Inbox(left, open - (items.size - left.size))
    }
}

/** Something saved to decide about later. [suggestion] is null until the coach has looked at it. */
data class InboxItem(val id: String, val text: String, val suggestion: InboxSuggestion?)

/** Where the coach would file an item, and [why]. A [filing] this build does not know is null. */
data class InboxSuggestion(val filing: InboxFiling?, val why: String)

/** A place for an inbox item. */
sealed interface InboxFiling {
    /** A note on a goal. */
    data class Goal(val id: String, val title: String? = null) : InboxFiling

    /** A knowledge note; without a [title] it is named by the start of its text. */
    data class Knowledge(val title: String? = null) : InboxFiling

    data object Journal : InboxFiling
}
