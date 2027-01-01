package com.fernandocorreia.khepri.feature.progress.ui.check.trends

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyScan
import com.fernandocorreia.khepri.feature.progress.domain.model.NumberProblem
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ScanMethod
import com.fernandocorreia.khepri.feature.progress.domain.model.TrendMetric
import com.fernandocorreia.khepri.feature.progress.domain.repository.BodyScanRepository
import com.fernandocorreia.khepri.feature.progress.domain.usecase.AddBodyScan
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteBodyScan
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadBodyScans
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.ui.check.CheckModelTest
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TrendsViewModelTest : CheckModelTest() {
    private val scans = FakeScans()
    private val saved = SavedStateHandle()
    private var opened: TrendsViewModel? = null
    private val model
        get() = opened ?: open()

    private val state
        get() = model.state.value

    private val page
        get() = (state.page.content as Loadable.Content).value

    private fun open(): TrendsViewModel {
        repository.checks = repository.checks.copy(checks = previewTrendsPage.checks)
        val actions =
            TrendsActions(
                LoadProgressChecks(repository),
                LoadBodyScans(scans),
                AddBodyScan(scans, writes),
                DeleteBodyScan(scans, writes),
            )
        return TrendsViewModel(actions, units, navigator, clock, bus, saved).also { opened = it }
    }

    private fun send(vararg events: TrendsEvent) {
        events.forEach { model.onEvent(it) }
        settle()
    }

    private fun dates() = state.stretches(page).map { stretch -> stretch.map { it.date.monthValue } }

    @Test
    fun `the line breaks where the way of measuring changes, and flexed photos have their own`() {
        watch(model.state)
        assertTrue(state.hasPoses(page))
        assertEquals(listOf(listOf(7, 8, 9), listOf(10, 11)), dates())
        send(TrendsEvent.Standing(PoseState.Flexed))
        assertEquals(listOf(listOf(11)), dates())
        send(TrendsEvent.Metric(TrendMetric.Waist))
        assertEquals(listOf(listOf(7, 8, 9, 10, 11, 11)), dates())
        assertEquals(emptyList<BodyScan>(), state.marks(page))
    }

    @Test
    fun `a scan is added in the person's own decimal mark, and is a mark on the chart`() {
        watch(model.state)
        val day = LocalDate.of(2026, 11, 2)
        send(TrendsEvent.Draft(ScanDraft(day, ScanMethod.Dexa, "18,4")), TrendsEvent.AddScan)
        assertEquals(listOf<Any>(Triple(day, ScanMethod.Dexa, 18.4)), scans.sent)
        assertEquals(listOf("1"), state.marks(page).map { it.id })
        assertEquals(ScanDraft(), state.draft)
        send(TrendsEvent.Show(TrendsOverlay.Delete(page.scans.orEmpty().single())), TrendsEvent.DeleteScan("1"))
        assertNull(state.overlay)
        assertEquals(emptyList<BodyScan>(), state.marks(page))
    }

    @Test
    fun `a percentage no scan gives is not sent`() {
        watch(model.state)
        val wrong =
            mapOf("" to NumberProblem.NotANumber, "1b" to NumberProblem.NotANumber, "90" to NumberProblem.OutOfBounds)
        wrong.forEach { (text, problem) ->
            send(TrendsEvent.Draft(ScanDraft(text = text)), TrendsEvent.AddScan)
            assertEquals(problem, state.draft.problem)
        }
        assertEquals(emptyList<Any>(), scans.sent)
    }

    @Test
    fun `a scan is sent once, and one refused keeps what was typed through a new process`() {
        watch(model.state)
        scans.gate = CompletableDeferred()
        send(TrendsEvent.Draft(ScanDraft(text = "20")), TrendsEvent.AddScan, TrendsEvent.AddScan)
        assertEquals(1, scans.sent.size)
        scans.refusal = Outcome.Err(offline)
        scans.gate?.complete(Unit)
        settle()
        assertEquals(offline, state.error)
        opened = null
        watch(model.state)
        assertEquals("20", state.draft.text)
    }

    @Test
    fun `without the scans the checks still show`() {
        scans.refusal = Outcome.Err(offline)
        watch(model.state)
        assertNull(page.scans)
        assertEquals(6, page.checks.size)
    }
}

private class FakeScans : BodyScanRepository {
    private var all = emptyList<BodyScan>()
    val sent = mutableListOf<Any>()
    var refusal: Outcome.Err? = null
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun scans(): Outcome<List<BodyScan>> = refusal ?: Outcome.Ok(all)

    override suspend fun add(scannedOn: LocalDate?, method: ScanMethod, bodyFatPct: Double): Outcome<List<BodyScan>> {
        sent += Triple(scannedOn, method, bodyFatPct)
        gate?.await()
        if (refusal == null) {
            val day = scannedOn ?: LocalDate.of(2026, 11, 19)
            all = listOf(BodyScan((all.size + 1).toString(), day, method, bodyFatPct)) + all
        }
        return scans()
    }

    override suspend fun delete(id: String): Outcome<List<BodyScan>> {
        all = all.filterNot { it.id == id }
        return scans()
    }
}
