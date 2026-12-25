package com.fernandocorreia.khepri.feature.today.domain.model

import java.time.Instant

/** The open nudges, newest first. [unread] counts all of them, also those past the end of [items]. */
data class Nudges(val items: List<Nudge>, val unread: Int)

/** A note from the coach that something needs the person. [href] is the web path it leads to. */
data class Nudge(
    val id: String,
    val title: String,
    val body: String,
    val href: String,
    val unread: Boolean,
    val at: Instant,
)
