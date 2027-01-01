package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.feature.progress.domain.model.BodyComposition
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyFat
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.Span
import com.fernandocorreia.khepri.feature.progress.domain.model.TrendMetric
import com.fernandocorreia.khepri.feature.progress.domain.model.posed
import com.fernandocorreia.khepri.feature.progress.domain.model.stretches
import com.fernandocorreia.khepri.feature.progress.domain.model.target
import com.fernandocorreia.khepri.feature.progress.domain.model.trend
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CheckTrendsTest {
    private fun check(
        day: Int,
        fat: Span?,
        basis: String? = "tape",
        pose: PoseState? = null,
        carried: Boolean = false,
    ) =
        ProgressCheck(
            id = "c$day",
            measuredOn = LocalDate.of(2026, 11, day),
            values = mapOf(Measure.Weight to 80.0 - day, Measure.Waist to 90.0),
            weightCarried = carried,
            pose = pose,
            composition = BodyComposition(bodyFat = fat?.let(::BodyFat), leanKg = fat?.let { Span(60.0, 65.0) }),
            basis = basis,
        )

    @Test
    fun `a trend breaks wherever the method or the model changes, and comes back as a new stretch`() {
        val checks =
            listOf(
                check(20, Span(17.0, 20.0), "tape"),
                check(15, Span(16.0, 20.0), "photo model-b"),
                check(10, Span(16.0, 21.0), "photo model-a"),
                check(5, Span(18.0, 25.0), "tape"),
                check(1, Span(19.0, 26.0), "tape"),
            )
        val stretches = checks.trend(TrendMetric.BodyFat).stretches()
        assertEquals(
            listOf(listOf(1, 5), listOf(10), listOf(15), listOf(20)),
            stretches.map { stretch -> stretch.map { it.date.dayOfMonth } },
        )
    }

    @Test
    fun `a tape and a scale do not depend on how the photos were read, so they never break`() {
        val checks = listOf(check(10, Span(1.0, 2.0), "photo"), check(1, Span(1.0, 2.0), "tape"))
        for (metric in listOf(TrendMetric.Waist, TrendMetric.Weight)) {
            assertEquals(1, checks.trend(metric).stretches().size, "$metric")
        }
    }

    @Test
    fun `flexed checks are apart, and one that does not say is relaxed`() {
        val checks =
            listOf(
                check(3, null, pose = PoseState.Flexed),
                check(2, null, pose = PoseState.Relaxed),
                check(1, null, pose = null),
            )
        assertEquals(listOf("c3"), checks.posed(PoseState.Flexed).map { it.id })
        assertEquals(listOf("c2", "c1"), checks.posed(PoseState.Relaxed).map { it.id })
    }

    @Test
    fun `a carried weight and a check without a range are no points`() {
        val checks = listOf(check(9, null, carried = true), check(2, Span(18.0, 21.0)))
        assertEquals(listOf(Span(78.0, 78.0)), checks.trend(TrendMetric.Weight).map { it.range })
        assertEquals(listOf(Span(18.0, 21.0)), checks.trend(TrendMetric.BodyFat).map { it.range })
        assertEquals(listOf(Span(60.0, 65.0)), checks.trend(TrendMetric.LeanMass).map { it.range })
    }

    @Test
    fun `the slider starts at the person's own estimate and stretches to it`() {
        val usual = Span(8.0, 28.0)
        fun scale(low: Double, high: Double) =
            BodyComposition(bodyFat = BodyFat(Span(low, high)), leanKg = Span(60.0, 62.0), targetPct = usual).target
        val inside = requireNotNull(scale(18.0, 22.0))
        assertEquals(20, inside.start)
        assertEquals(8..28, inside.range)
        assertEquals(8..36, scale(34.0, 38.0)?.range)
        assertEquals(6..28, scale(4.0, 8.0)?.range)
        assertTrue(inside.isLow(10))
        assertFalse(inside.isLow(11))
    }

    @Test
    fun `there is no slider without the server's range, a lean mass or an estimate`() {
        val fat = BodyFat(Span(18.0, 22.0))
        assertNull(BodyComposition(bodyFat = fat, leanKg = Span(60.0, 62.0)).target)
        assertNull(BodyComposition(bodyFat = fat, targetPct = Span(8.0, 28.0)).target)
        assertNull(BodyComposition(leanKg = Span(60.0, 62.0), targetPct = Span(8.0, 28.0)).target)
    }
}
