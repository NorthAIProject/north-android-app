package com.fernandocorreia.khepri.feature.today.ui.myday

import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DayFast
import java.time.Duration
import java.time.Instant

/**
 * A running fast as it stands at [now]: elapsed minutes and progress counted from [DayFast.startedAt], as the server
 * counts them, so a stored day keeps ticking. The phase stays the server's, as iOS shows it. An ended fast, or a [now]
 * before the start, is returned as it came.
 */
internal fun DayFast.at(now: Instant): DayFast {
    if (endedAt != null || now.isBefore(startedAt)) return this
    val elapsed = Duration.between(startedAt, now)
    val progress = if (targetHours > 0) elapsed.seconds / (targetHours * SECONDS_PER_HOUR) else 0.0
    return copy(elapsedMinutes = elapsed.toMinutes().toInt(), fraction = progress.coerceAtMost(1.0))
}

/** What the fast sheet offers: end the running fast on today, or start one (iOS `DayCardDetail`, any day). */
internal enum class FastControls {
    End,
    Start,
}

internal fun fastControls(day: Day): FastControls =
    if (day.isToday && day.fast != null && day.fast?.endedAt == null) FastControls.End else FastControls.Start

/** iOS's start presets, in hours. */
internal val FAST_PRESETS: List<Int> = listOf(12, 16, 18, 24)

private const val SECONDS_PER_HOUR = 3_600.0
