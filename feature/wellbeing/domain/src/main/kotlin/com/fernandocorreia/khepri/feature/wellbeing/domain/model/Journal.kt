package com.fernandocorreia.khepri.feature.wellbeing.domain.model

import java.time.Instant

data class Journal(val entries: List<JournalEntry>, val trend: MoodTrend)

data class JournalEntry(val id: String, val content: String, val mood: Int?, val at: Instant)

/** The averages, out of 5, of the last [checkIns] check-ins. With none there is nothing to show. */
data class MoodTrend(val mood: Double, val energy: Double, val checkIns: Int)
