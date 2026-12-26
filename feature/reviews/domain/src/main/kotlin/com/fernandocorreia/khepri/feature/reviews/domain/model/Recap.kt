package com.fernandocorreia.khepri.feature.reviews.domain.model

import com.fernandocorreia.khepri.core.model.AreaDay
import java.time.Instant
import java.time.LocalDate

/** The two windows a recap covers, both ending today. */
enum class RecapRange {
    Week,
    Month,
}

data class RecapTotals(val activeDays: Int, val workouts: Int, val sets: Int, val foodLogs: Int, val checkIns: Int)

/** The last 7 or 30 days, [until] included. [before] is the same window just before it. */
data class Recap(
    val since: LocalDate,
    val until: LocalDate,
    val totals: RecapTotals,
    val before: RecapTotals,
    val checkInStreak: Int,
    val days: List<AreaDay>,
    val highlights: List<RecapHighlight>,
)

/** [title] is the server's, in the person's language. */
data class RecapHighlight(val title: String, val at: Instant)

/** Who sees a recap posted to the feed: it shows with training, which may not be shared. */
enum class RecapAudience {
    Friends,
    OnlyYou,
}
