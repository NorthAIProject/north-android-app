package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPhoto
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.model.Reading
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** iOS `ProgressCheckHistoryTests`. */
class ProgressChecksTest {
    private val october: LocalDate = LocalDate.of(2026, 10, 1)

    @Test
    fun `numbers compare with the check before, and a carried weight neither shows a change nor is a base for one`() {
        val older =
            check("a", 0, mapOf(Measure.Weight to 81.0, Measure.Waist to 86.0, Measure.Hips to 99.0), carried = true)
        val newer = check("b", 7, mapOf(Measure.Weight to 80.2, Measure.Waist to 84.9, Measure.Hips to 99.0))
        val carried = check("c", 14, mapOf(Measure.Weight to 80.2), carried = true)
        val list = ProgressChecks(listOf(carried, newer, older), CheckReminder())
        assertEquals(
            listOf(
                listOf(Reading(Measure.Weight, 80.2, change = null, carried = true)),
                listOf(
                    Reading(Measure.Weight, 80.2, change = null, carried = false),
                    Reading(Measure.Waist, 84.9, change = -1.1, carried = false),
                    Reading(Measure.Hips, 99.0, change = null, carried = false),
                ),
                listOf(
                    Reading(Measure.Weight, 81.0, change = null, carried = true),
                    Reading(Measure.Waist, 86.0, change = null, carried = false),
                    Reading(Measure.Hips, 99.0, change = null, carried = false),
                ),
            ),
            list.history(StatsUnits.Metric).map { it.second },
        )
    }

    @Test
    fun `a change is worked out in the person's units, and rounded after`() {
        val older = check("a", 0, mapOf(Measure.Weight to 80.0, Measure.Waist to 90.0))
        val newer = check("b", 7, mapOf(Measure.Weight to 79.0, Measure.Waist to 90.1))
        val readings = newer.readings(older, StatsUnits.Imperial)
        assertEquals(-2.2, readings.first().change)
        // A tenth of a centimetre is no tenth of an inch.
        assertEquals(null, readings.last().change)
        assertEquals(174.2, readings.first().value, 0.05)
    }

    @Test
    fun `each pose's last photo is the newest any check has`() {
        val new = check("new", 7, photos = mapOf(Pose.Front to photo("new-front")))
        val old = check("old", 0, photos = mapOf(Pose.Front to photo("old-front"), Pose.Side to photo("old-side")))
        assertEquals(
            mapOf(Pose.Front to photo("new-front"), Pose.Side to photo("old-side")),
            ProgressChecks(listOf(new, old), CheckReminder()).lastPhotos,
        )
    }

    private fun photo(id: String) = CheckPhoto("https://storage.test/$id", id)

    private fun check(
        id: String,
        daysOn: Long,
        values: Map<Measure, Double> = emptyMap(),
        carried: Boolean = false,
        photos: Map<Pose, CheckPhoto> = emptyMap(),
    ) = ProgressCheck(id, october.plusDays(daysOn), values, carried, photos = photos)
}
