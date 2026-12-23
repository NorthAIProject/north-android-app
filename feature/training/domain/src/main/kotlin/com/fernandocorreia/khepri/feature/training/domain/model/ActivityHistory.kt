package com.fernandocorreia.khepri.feature.training.domain.model

import java.time.Instant

/** What was done lately, newest first, and the [kinds] of activity there are to log. */
data class ActivityHistory(val recent: List<ActivitySession>, val kinds: List<ActivityKind>)

/** A timed or logged session. [name] is the server's, in the language of the account. */
data class ActivitySession(
    val id: String,
    val name: String,
    val startedAt: Instant,
    val minutes: Int,
    val calories: Double? = null,
)

data class ActivityKind(val code: String, val name: String, val category: String)
