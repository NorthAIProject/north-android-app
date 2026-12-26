package com.fernandocorreia.khepri.feature.progress.data

import com.fernandocorreia.khepri.core.api.endpoint.InsightsApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.data.repository.InsightsRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.domain.model.Change
import com.fernandocorreia.khepri.feature.progress.domain.model.ComparedWindow
import com.fernandocorreia.khepri.feature.progress.domain.model.Comparison
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsWindow
import com.fernandocorreia.khepri.feature.progress.domain.model.LabelledChart
import com.fernandocorreia.khepri.feature.progress.domain.model.LabelledSeries
import com.fernandocorreia.khepri.feature.progress.domain.model.TimelineFilter
import com.fernandocorreia.khepri.feature.progress.domain.model.UsualState
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class InsightsRepositoryImplTest {
    private val server = ProgressServer()
    private val repository = InsightsRepositoryImpl(server.retrofit.create(InsightsApi::class.java))

    @AfterEach fun stop() = server.close()

    @Test
    fun `the summary asks for its window and maps the golden`() = runTest {
        server.answer(Goldens.file("insights-summary"))

        val summary = repository.summary("week").value()

        assertEquals("/api/v1/insights?range=week", server.asked())
        assertEquals("week", summary.range.key)
        assertEquals(InsightsWindow("month", "Last 30 days"), summary.range.options.last())
        assertTrue(summary.scores.isNotEmpty())
        assertTrue(summary.pinned.isNotEmpty())
    }

    @Test
    fun `a number with no window before has no change, and one without a page opens none`() = runTest {
        server.answer(
            Goldens.file("insights-summary") { summary ->
                summary.editFirst("pinned") { pinned ->
                    pinned
                        .edit("delta") { it.with("hasPrior", JsonPrimitive(false)) }
                        .with("metricKey", JsonPrimitive(""))
                }
            }
        )

        val number = repository.summary("week").value().pinned.first()

        assertNull(number.change)
        assertNull(number.metricKey)
    }

    @Test
    fun `the health list is the server's`() = runTest {
        server.answer(Goldens.file("insights-health"))

        val metrics = repository.health().value()

        assertEquals("/api/v1/insights/health", server.asked())
        assertEquals(listOf("steps", "vo2max"), metrics.map { it.key })
        assertEquals("11200", metrics.first().latest)
        assertEquals(listOf(8800.0, 11200.0), metrics.first().recent)
        assertEquals(listOf(UsualState.Above, null), metrics.map { it.usual })
    }

    @Test
    fun `a usual this build does not know is left unsaid`() = runTest {
        server.answer(
            Goldens.file("insights-health") { health ->
                health.editFirst("metrics") { metric ->
                    metric.edit("usual") { it.with("state", JsonPrimitive("sideways")) }
                }
            }
        )

        assertNull(repository.health().value().first().usual)
    }

    @Test
    fun `recovery keeps its signals and says when it is strained`() = runTest {
        server.answer(Goldens.file("insights-recovery"))

        val recovery = requireNotNull(repository.recovery().value())

        assertEquals("/api/v1/insights/recovery", server.asked())
        assertEquals("Under your usual", recovery.label)
        assertTrue(recovery.isStrained)
        assertEquals(listOf("hrv", "resting-heart-rate", "sleep"), recovery.signals.map { it.key })
        assertEquals(UsualState.Below, recovery.signals.first().usual)
    }

    @Test
    fun `no fresh readings means no recovery`() = runTest {
        server.answer(Goldens.file("insights-recovery") { it.with("hasData", JsonPrimitive(false)) })

        assertNull(repository.recovery().value())
    }

    @Test
    fun `a metric maps its chart, its trend and the window before`() = runTest {
        server.answer(Goldens.file("insights-metric"))

        val metric = repository.metric("sleep", "week").value()

        assertEquals("/api/v1/insights/metrics/sleep?range=week", server.asked())
        assertEquals("7.3 h a night", metric.headline)
        assertEquals("up", metric.trend)
        assertEquals(
            LabelledChart(listOf("Mon", "Tue", "Wed"), listOf(LabelledSeries("Sleep", listOf(7.2, 6.8, 7.9)))),
            metric.chart,
        )
        assertEquals(
            Comparison(ComparedWindow("This week", "7.3 h", 100), ComparedWindow("Last week", "7.0 h", 96)),
            metric.comparison,
        )
        assertFalse(metric.isFromHealth)
    }

    @Test
    fun `a metric with no data and no window before has neither chart nor trend`() = runTest {
        server.answer(
            Goldens.file("insights-metric") { metric ->
                metric
                    .with("hasData", JsonPrimitive(false))
                    .edit("trend") { it.with("hasPrior", JsonPrimitive(false)) }
                    .edit("comparison") { it.with("hasPrior", JsonPrimitive(false)) }
            }
        )

        val metric = repository.metric("sleep", "week").value()

        assertNull(metric.chart)
        assertNull(metric.trend)
        assertNull(metric.comparison)
    }

    @Test
    fun `a health metric has its usual band, never under zero`() = runTest {
        server.answer(Goldens.file("insights-metric-health"))
        server.answer(
            Goldens.file("insights-metric-health") { metric ->
                metric.edit("usual") { it.with("mean", JsonPrimitive(1)).with("sd", JsonPrimitive(4)) }
            }
        )

        val metric = repository.metric("steps", "month").value()
        val narrow = repository.metric("steps", "month").value()

        assertTrue(metric.isFromHealth)
        assertTrue(requireNotNull(metric.usual).run { low < high && text.isNotEmpty() })
        assertEquals(0.0 to 5.0, requireNotNull(narrow.usual).run { low to high })
    }

    @Test
    fun `an area without enough logged has no score, this week or before`() = runTest {
        server.answer(Goldens.file("insights-areas"))

        val areas = repository.areas().value()

        assertEquals("/api/v1/insights/areas?weeks=8", server.asked())
        assertEquals(78, areas.areas.first().points)
        assertEquals(listOf(64, 78), areas.areas.first().weeks)
        assertNull(areas.areas.last().points)
        assertEquals(listOf(null, null), areas.areas.last().weeks)
        assertEquals(2, areas.focus.size)
    }

    @Test
    fun `consistency chunks its days into weeks`() = runTest {
        server.answer(Goldens.file("insights-consistency"))

        val consistency = repository.consistency().value()

        assertEquals("/api/v1/insights/consistency", server.asked())
        assertEquals(listOf(7, 4), consistency.weeks.map { it.size })
        assertEquals(LocalDate.of(2026, 10, 5), consistency.weeks.last().first().date)
        assertEquals(4, consistency.activeDays)
        assertEquals(1.0, consistency.usualPerWeek)
        assertEquals(3, consistency.bestWeek)
    }

    @Test
    fun `consistency before there is a usual says none`() = runTest {
        server.answer(Goldens.file("insights-consistency") { it.with("usualPerWeek", JsonPrimitive(0)) })

        assertNull(repository.consistency().value().usualPerWeek)
    }

    @Test
    fun `the timeline asks for a kind only when one is picked`() = runTest {
        repeat(2) { server.answer(Goldens.file("insights-timeline")) }

        val timeline = repository.timeline("week", null).value()
        repository.timeline("month", "check_in")

        assertEquals("/api/v1/insights/timeline?range=week", server.asked())
        assertEquals("/api/v1/insights/timeline?range=month&kind=check_in", server.asked())
        assertEquals(Instant.parse("2026-09-21T07:30:00Z"), timeline.entries.single().at)
        assertEquals(
            listOf(TimelineFilter(null, "Everything", 1), TimelineFilter("check_in", "Check-ins", 1)),
            timeline.filters,
        )
    }

    @Test
    fun `an unknown metric is not found, and a body that cannot be read is invalid`() = runTest {
        server.answer("""{"error":{"message":"Not found"}}""", code = 404)
        server.answer("""{"scores":[]}""")

        assertEquals(Outcome.Err(AppError.NotFound("Not found")), repository.metric("nope", "week"))
        assertEquals(Outcome.Err(AppError.InvalidResponse), repository.summary("week"))
    }

    @Test
    fun `a number's change and small chart come from the server`() = runTest {
        server.answer(
            Goldens.file("insights-summary") { summary ->
                summary.editFirst("pinned") { pinned ->
                    pinned.edit("delta") {
                        it.with("hasPrior", JsonPrimitive(true))
                            .with("direction", JsonPrimitive(-1))
                            .with("pct", JsonPrimitive(6))
                    }
                }
            }
        )

        assertEquals(Change(-1, 6.0), repository.summary("week").value().pinned.first().change)
    }

    @Test
    fun `no metrics is an empty list`() = runTest {
        server.answer(Goldens.file("insights-health") { it.with("metrics", JsonArray(emptyList())) })

        assertEquals(emptyList<Any>(), repository.health().value())
    }
}
