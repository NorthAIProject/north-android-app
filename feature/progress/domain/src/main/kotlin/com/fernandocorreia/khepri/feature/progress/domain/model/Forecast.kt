package com.fernandocorreia.khepri.feature.progress.domain.model

/** What a [Forecast] is about. */
sealed interface ForecastOf {
    data class Lift(val key: String, val name: String) : ForecastOf

    data object BodyWeight : ForecastOf

    data object Waist : ForecastOf
}

/** The range a number is expected in, [offsetDays] from today; [mid] is never shown as a promise. */
data class ForecastPoint(val offsetDays: Int, val low: Double, val mid: Double, val high: Double)

/** Where a day's range sits on a track that spans everything its forecast does, each 0 to 1. */
data class RangeBar(val low: Double, val mid: Double, val high: Double, val now: Double)

/**
 * One number and its range on each day ahead. [needs] says what is missing when it is not [isReady]; [note] is a lift's
 * state and [footnote] when the target weight is expected, all in the server's words.
 */
data class Forecast(
    val of: ForecastOf,
    val unit: String,
    val isReady: Boolean,
    val now: Double? = null,
    val points: List<ForecastPoint> = emptyList(),
    val needs: List<String> = emptyList(),
    val trackRecord: String? = null,
    val note: String? = null,
    val footnote: String? = null,
) {
    /** The furthest day ahead there is a range for. */
    val reach: Int
        get() = points.lastOrNull()?.offsetDays ?: 0

    fun point(offsetDays: Int): ForecastPoint? = points.firstOrNull { it.offsetDays == offsetDays }

    /** The day's range on its track; null without one. A forecast that never moves still gets a track. */
    fun bar(offsetDays: Int): RangeBar? {
        val point = point(offsetDays)
        if (point == null || now == null) return null
        val low = minOf(now, points.minOf { it.low })
        val high = maxOf(now, points.maxOf { it.high })
        val room = maxOf((high - low) * ROOM, kotlin.math.abs(now) * LEVEL_ROOM, LEAST_ROOM)
        val start = low - room
        val span = high + room - start
        return RangeBar(
            low = (point.low - start) / span,
            mid = (point.mid - start) / span,
            high = (point.high - start) / span,
            now = (now - start) / span,
        )
    }

    private companion object {
        const val ROOM = 0.08
        const val LEVEL_ROOM = 0.005
        const val LEAST_ROOM = 0.1
    }
}
