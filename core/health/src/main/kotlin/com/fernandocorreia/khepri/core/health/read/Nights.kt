package com.fernandocorreia.khepri.core.health.read

import com.fernandocorreia.khepri.core.model.DailyAmount
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/**
 * iOS `SleepNights` and `SleepStages`. A night belongs to the day it ends. Health Connect has a record per night, so
 * the whole of it goes to that day; iOS has loose stretches, and one that ended before midnight counts for the day
 * before.
 */
internal class Nights(records: List<SleepRecord>, private val zone: ZoneId) {
    private val byDay: Map<LocalDate, List<SleepRecord>> =
        records.groupBy { it.end.atZone(zone).toLocalDate() }.toSortedMap()

    /**
     * Minutes asleep. Two apps that recorded one night overlap, so their stretches are joined before they are added.
     */
    fun minutesAsleep(): List<DailyAmount> =
        byDay
            .map { (day, records) ->
                DailyAmount(day, records.flatMap { it.asleep() }.joined().minutes().toTenths())
            }
            .filter { it.value > 0 }

    /**
     * The night's stages. Two apps cannot be joined here: "deep" and "light" for one minute do not add up. The app with
     * the most staged time has the night, and its blocks of one stage that touch become one.
     */
    fun stages(): List<StageBlock> =
        byDay.values.flatMap { records ->
            val byApp = records.groupBy({ it.app }, { it.staged() }).mapValues { it.value.flatten() }
            val fullest =
                byApp.entries
                    .sortedBy { it.key }
                    .maxByOrNull { (_, blocks) ->
                        blocks.sumOf { Duration.between(it.start, it.end).seconds }
                    }
            touching(fullest?.value.orEmpty())
        }

    private fun SleepRecord.asleep(): List<Stretch> =
        if (stages.isEmpty()) listOf(Stretch(start, end))
        else stages.filterNot { it.stage in NOT_ASLEEP }.map { Stretch(it.start, it.end) }

    private fun SleepRecord.staged() = stages.filter { it.stage in STAGED && it.end > it.start }

    private fun touching(blocks: List<StageBlock>): List<StageBlock> =
        blocks
            .sortedBy { it.start }
            .fold(emptyList()) { done, next ->
                val last = done.lastOrNull()
                if (last != null && last.stage == next.stage && next.start <= last.end)
                    done.dropLast(1) + last.copy(end = maxOf(last.end, next.end))
                else done + next
            }

    private companion object {
        val NOT_ASLEEP = setOf(SleepStage.Awake, SleepStage.OutOfBed)
        val STAGED = setOf(SleepStage.Deep, SleepStage.Rem, SleepStage.Light, SleepStage.Awake)
    }
}

/** Two apps that recorded the same minutes overlap: what they share becomes one stretch. */
internal fun List<Stretch>.joined(): List<Stretch> = sortedBy {
    it.start
}
    .fold(emptyList()) { done, next ->
        val last = done.lastOrNull()
        if (last != null && next.start <= last.end) done.dropLast(1) + last.copy(end = maxOf(last.end, next.end))
        else done + next
    }

internal fun List<Stretch>.minutes(): Double = sumOf { Duration.between(it.start, it.end).seconds } / SECONDS_PER_MINUTE

private const val SECONDS_PER_MINUTE = 60.0
