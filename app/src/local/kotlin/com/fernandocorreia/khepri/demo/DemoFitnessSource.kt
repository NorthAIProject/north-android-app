package com.fernandocorreia.khepri.demo

import com.fernandocorreia.khepri.core.common.FitnessSource
import com.fernandocorreia.khepri.core.common.FitnessSpan
import com.fernandocorreia.khepri.core.model.DailyAmount
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.FitnessWorkout
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.WorkoutKind
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlin.math.round

/** iOS `DemoFitnessSource`, with VO2 max added: the same two weeks before any day, once a launch asked for them. */
internal class DemoFitnessSource @Inject constructor(private val clock: Clock) : FitnessSource {
    override val isAvailable: Boolean
        get() = DemoHealth.isOn

    override suspend fun read(today: LocalDate, span: FitnessSpan): Outcome<FitnessSnapshot> {
        fun workout(kind: WorkoutKind, ago: Long, minutes: Long, meters: Double? = null) =
            FitnessWorkout(
                id = "demo-$ago",
                kind = kind,
                start = today.minusDays(ago).atTime(MORNING).atZone(clock.zone).toInstant(),
                duration = Duration.ofMinutes(minutes),
                meters = meters,
            )
        val steps = STEPS.mapIndexed { ago, count -> DailyAmount(today.minusDays(ago.toLong()), count) }.reversed()
        return Outcome.Ok(
            FitnessSnapshot(
                steps = steps,
                distanceKm = steps.map { it.copy(value = round(it.value * KM_PER_STEP * TENTHS) / TENTHS) },
                workouts =
                    listOf(
                        workout(WorkoutKind.Run, ago = 1, minutes = 38, meters = 6_200.0),
                        workout(WorkoutKind.Strength, ago = 3, minutes = 45),
                        workout(WorkoutKind.Run, ago = 5, minutes = 52, meters = 8_100.0),
                        workout(WorkoutKind.Run, ago = 8, minutes = 38, meters = 6_100.0),
                    ),
                vo2Max =
                    VO2_MAX.mapIndexed { index, value ->
                        DailyAmount(today.minusDays((VO2_MAX.lastIndex - index) * DAYS_BETWEEN_VO2_MAX), value)
                    },
            )
        )
    }

    private companion object {
        /** From today back. */
        val STEPS =
            listOf(
                    6_840,
                    9_120,
                    11_460,
                    7_310,
                    12_880,
                    8_050,
                    10_240,
                    7_920,
                    11_030,
                    6_480,
                    9_870,
                    13_150,
                    8_620,
                    9_410,
                )
                .map(Int::toDouble)
        val VO2_MAX = listOf(40.8, 41.2, 41.1, 41.9)
        val MORNING: LocalTime = LocalTime.of(7, 15)
        const val DAYS_BETWEEN_VO2_MAX = 12L
        const val KM_PER_STEP = 0.00074
        const val TENTHS = 10
    }
}
