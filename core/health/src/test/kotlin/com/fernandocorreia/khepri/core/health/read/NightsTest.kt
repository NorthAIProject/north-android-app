package com.fernandocorreia.khepri.core.health.read

import com.fernandocorreia.khepri.core.model.DailyAmount
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** iOS `SleepNightsTests` and the stage cases of `MyDayHealthTests`, plus what only Health Connect has. */
class NightsTest {
    private fun at(day: Int, hour: Int, minute: Int = 0): Instant =
        LocalDate.of(2026, 9, day).atTime(hour, minute).toInstant(ZoneOffset.UTC)

    private fun day(day: Int): LocalDate = LocalDate.of(2026, 9, day)

    private fun nights(vararg records: SleepRecord) = Nights(records.toList(), ZoneOffset.UTC)

    @Test
    fun `overlapping devices count the night once`() {
        val watch = SleepRecord("watch", at(19, 23), at(20, 7))
        val phone = SleepRecord("phone", at(20, 0), at(20, 6, 30))
        assertEquals(listOf(DailyAmount(day(20), 480.0)), nights(watch, phone).minutesAsleep())
    }

    @Test
    fun `a night belongs to the morning it ends, and a nap to its own day`() {
        val nap = SleepRecord("watch", at(20, 14), at(20, 14, 30))
        val night = SleepRecord("watch", at(20, 23), at(21, 6))
        assertEquals(
            listOf(DailyAmount(day(20), 30.0), DailyAmount(day(21), 420.0)),
            nights(night, nap).minutesAsleep(),
        )
    }

    @Test
    fun `time awake or out of bed is not sleep`() {
        val night =
            SleepRecord(
                "watch",
                at(19, 23),
                at(20, 3),
                listOf(
                    StageBlock(SleepStage.Light, at(19, 23), at(20, 1)),
                    StageBlock(SleepStage.Awake, at(20, 1), at(20, 1, 20)),
                    StageBlock(SleepStage.OutOfBed, at(20, 1, 20), at(20, 1, 30)),
                    StageBlock(SleepStage.Asleep, at(20, 1, 30), at(20, 3)),
                ),
            )
        assertEquals(listOf(DailyAmount(day(20), 210.0)), nights(night).minutesAsleep())
    }

    @Test
    fun `a night nobody slept is not a figure`() {
        val awake = StageBlock(SleepStage.Awake, at(20, 1), at(20, 2))
        assertEquals(
            emptyList<DailyAmount>(),
            nights(SleepRecord("watch", at(20, 1), at(20, 2), listOf(awake))).minutesAsleep(),
        )
    }

    @Test
    fun `the app with the most staged time has the night, and its touching blocks join`() {
        val watch =
            SleepRecord(
                "watch",
                at(19, 23),
                at(20, 3),
                listOf(
                    StageBlock(SleepStage.Light, at(20, 0), at(20, 1)),
                    StageBlock(SleepStage.Light, at(19, 23), at(20, 0)),
                    StageBlock(SleepStage.Deep, at(20, 1), at(20, 2)),
                    StageBlock(SleepStage.Asleep, at(20, 2), at(20, 2, 30)),
                    StageBlock(SleepStage.Light, at(20, 2, 30), at(20, 3)),
                ),
            )
        val phone =
            SleepRecord(
                "phone",
                at(19, 23),
                at(20, 7),
                listOf(
                    StageBlock(SleepStage.Rem, at(20, 1), at(20, 2)),
                    StageBlock(SleepStage.Asleep, at(20, 2), at(20, 7)),
                ),
            )
        assertEquals(
            listOf(
                StageBlock(SleepStage.Light, at(19, 23), at(20, 1)),
                StageBlock(SleepStage.Deep, at(20, 1), at(20, 2)),
                StageBlock(SleepStage.Light, at(20, 2, 30), at(20, 3)),
            ),
            nights(phone, watch).stages(),
        )
    }

    @Test
    fun `each night goes to its own fullest app`() {
        fun one(app: String, day: Int, hours: Int) =
            SleepRecord(
                app,
                at(day, 0),
                at(day, hours),
                listOf(StageBlock(SleepStage.Deep, at(day, 0), at(day, hours))),
            )
        assertEquals(
            listOf(
                StageBlock(SleepStage.Deep, at(20, 0), at(20, 3)),
                StageBlock(SleepStage.Deep, at(21, 0), at(21, 4)),
            ),
            nights(one("a", 20, 3), one("b", 20, 2), one("a", 21, 1), one("b", 21, 4)).stages(),
        )
    }
}
