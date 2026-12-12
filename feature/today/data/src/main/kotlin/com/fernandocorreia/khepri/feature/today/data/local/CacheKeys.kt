package com.fernandocorreia.khepri.feature.today.data.local

import com.fernandocorreia.khepri.core.api.model.DayResponseDto
import com.fernandocorreia.khepri.core.api.model.TodayResponseDto
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.feature.today.data.remote.toDay
import com.fernandocorreia.khepri.feature.today.data.remote.toToday
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.Today
import java.time.Clock
import java.time.LocalDate

/** Today's snapshots. Only today's and yesterday's `day:` rows are kept on disk. */
internal object CacheKeys {
    const val DAY_PREFIX = "day:"

    val TODAY: Snapshot<TodayResponseDto, Today> =
        Snapshot("today", TodayResponseDto.serializer(), TodayResponseDto::toToday)

    fun day(date: LocalDate): Snapshot<DayResponseDto, Day> =
        Snapshot(DAY_PREFIX + date, DayResponseDto.serializer(), DayResponseDto::toDay)

    /** The days kept on disk: today and yesterday, by [clock]. */
    fun keptDays(clock: Clock): List<LocalDate> = LocalDate.now(clock).let { listOf(it, it.minusDays(1)) }
}
