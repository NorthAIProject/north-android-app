package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.Instant

/** What was logged in a window, newest first. [isCut] when there was more than the server sends. */
data class Timeline(val entries: List<TimelineEntry>, val filters: List<TimelineFilter>, val isCut: Boolean)

data class TimelineEntry(val label: String, val at: Instant, val title: String, val detail: String)

/** A kind of entry to show alone, or everything when [kind] is null. */
data class TimelineFilter(val kind: String?, val label: String, val count: Int)
