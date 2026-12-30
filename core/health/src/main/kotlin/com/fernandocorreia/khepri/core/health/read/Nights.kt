package com.fernandocorreia.khepri.core.health.read

import com.fernandocorreia.khepri.core.model.DailyAmount
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private data class Stretch(val start: Instant, val end: Instant)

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
                val asleep =
                    joined(records.flatMap { it.asleep() }).sumOf { Duration.between(it.start, it.end).seconds }
                DailyAmount(day, (asleep / SECONDS_PER_MINUTE).toTenths())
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

    private fun joined(stretches: List<Stretch>): List<Stretch> =
        stretches
            .sortedBy { it.start }
            .fold(emptyList()) { done, next ->
                val last = done.lastOrNull()
                if (last != null && next.start <= last.end)
                    done.dropLast(1) + last.copy(end = maxOf(last.end, next.end))
                else done + next
            }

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
        const val SECONDS_PER_MINUTE = 60.0
        val NOT_ASLEEP = setOf(SleepStage.Awake, SleepStage.OutOfBed)
        val STAGED = setOf(SleepStage.Deep, SleepStage.Rem, SleepStage.Light, SleepStage.Awake)
    }
}
