package com.fernandocorreia.khepri.feature.wellbeing.ui.care

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.CareChange
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.ChangeCare
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LoadCare
import com.fernandocorreia.khepri.feature.wellbeing.ui.FakeCare
import com.fernandocorreia.khepri.feature.wellbeing.ui.ModelTest
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CareViewModelTest : ModelTest() {
    private val repository = FakeCare()
    private val saved = SavedStateHandle()
    private val model by lazy { build() }

    private fun build() =
        CareViewModel(
            LoadCare(repository),
            ChangeCare(repository, bus, immediateAccountWrites()),
            navigator,
            clock,
            bus,
            saved,
        )

    private val state
        get() = model.state.value

    private val shown: Care
        get() = (state.page.content as Loadable.Content).value

    private fun send(vararg events: CareEvent) {
        events.forEach(model::onEvent)
        advance()
    }

    @Test
    fun `a double tap logs one drink`() {
        watch(model.state)
        repository.gate = CompletableDeferred()
        send(CareEvent.Drink(250), CareEvent.Drink(250))
        assertEquals(false, state.canDrink)
        repository.gate?.complete(Unit)
        advance()
        assertEquals(listOf<CareChange>(CareChange.AddDrink(250)), repository.changes)
        assertEquals(1500, shown.water.totalMl)
        assertEquals(true, state.canDrink)
        assertEquals(listOf(DataScope.Day), bus.emitted)
    }

    @Test
    fun `changes go one after another, and the last answer is what shows`() {
        watch(model.state)
        val first = CompletableDeferred<Unit>()
        repository.gate = first
        send(CareEvent.Drink(500), CareEvent.MarkHabit("read", done = true))
        assertEquals(listOf<CareChange>(CareChange.AddDrink(500)), repository.changes)
        assertEquals(setOf("water", "read"), state.pending)
        repository.gate = null
        first.complete(Unit)
        advance()
        assertEquals(listOf(CareChange.AddDrink(500), CareChange.MarkHabit("read", done = true)), repository.changes)
        assertEquals(1750, shown.water.totalMl)
        assertEquals(emptySet<String>(), state.pending)
    }

    @Test
    fun `a change waiting its turn is made though the screen has gone`() {
        watch(model.state)
        val first = CompletableDeferred<Unit>()
        repository.gate = first
        send(CareEvent.Drink(500), CareEvent.MarkHabit("read", done = true))
        ViewModelStore().apply { put("care", model) }.clear()
        first.complete(Unit)
        advance()
        assertEquals(2, repository.changes.size)
    }

    @Test
    fun `a read that began before a write does not replace its answer`() {
        watch(model.state)
        val read = CompletableDeferred<Unit>()
        repository.readGate = read
        send(CareEvent.Refresh)
        repository.readGate = null
        send(CareEvent.Drink(250))
        assertEquals(1500, shown.water.totalMl)
        // Held back, so that only the older read has landed.
        repository.readGate = CompletableDeferred()
        read.complete(Unit)
        advance()
        assertEquals(1500, shown.water.totalMl)
    }

    @Test
    fun `a refused change keeps the page and says why, where it was made`() {
        watch(model.state)
        repository.refusal = offline
        send(CareEvent.SwitchReminder("tea", on = true))
        assertEquals(repository.care, shown)
        assertEquals(CareRefusal(CarePart.Reminders, offline), state.refusal)
        assertEquals(1, repository.reads)
        repository.refusal = null
        send(CareEvent.SwitchReminder("tea", on = true))
        assertNull(state.refusal)
    }

    @Test
    fun `a drink undone elsewhere has the page read again`() {
        watch(model.state)
        repository.refusal = AppError.NotFound(null)
        send(CareEvent.UndoDrink("glass"))
        assertEquals(2, repository.reads)
        assertNull(state.refusal)
        // Marking what is gone did not happen, so that says so.
        send(CareEvent.MarkHabit("read", done = true))
        assertEquals(CareRefusal(CarePart.Habits, AppError.NotFound(null)), state.refusal)
        assertEquals(3, repository.reads)
    }

    @Test
    fun `a write elsewhere to the day reloads Care`() {
        watch(model.state)
        repository.care = previewCare.copy(lastNight = null)
        bus.changed(DataScope.Day)
        advance()
        assertNull(shown.lastNight)
        bus.changed(DataScope.Goals)
        advance()
        assertEquals(2, repository.reads)
    }

    @Test
    fun `another amount is between 1 and 5000 ml, and goes once it is in`() {
        watch(model.state)
        listOf("", "0", "5001", "2,5", "abc").forEach {
            send(CareEvent.Amount(it), CareEvent.DrinkAmount)
            assertNull(state.amountMl)
        }
        assertEquals(emptyList<CareChange>(), repository.changes)
        repository.refusal = offline
        send(CareEvent.Amount("330"), CareEvent.DrinkAmount)
        assertEquals("330", state.amount)
        assertEquals("330", saved["care-amount"])
        repository.refusal = null
        send(CareEvent.DrinkAmount)
        assertEquals("", state.amount)
        assertEquals(CareChange.AddDrink(330), repository.changes.last())
    }

    @Test
    fun `the sleep sheet opens on the night that was logged, or on a new one`() {
        watch(model.state)
        send(CareEvent.LogNight)
        repository.care = previewCare.copy(lastNight = null)
        send(CareEvent.Refresh)
        send(CareEvent.LogNight)
        assertEquals(
            listOf<Route>(Sheet.LogSleep(452, quality = 4, "23:10", "06:45", "Hot", "2026-10-14"), Sheet.LogSleep()),
            navigator.pushed,
        )
    }

    @Test
    fun `a page that does not load says so, and one that is there stays`() {
        repository.unread = offline
        watch(model.state)
        assertEquals(Loadable.Failed(offline), state.page.content)
        repository.unread = null
        send(CareEvent.Refresh)
        assertEquals(previewCare, shown)
        repository.unread = offline
        send(CareEvent.Refresh)
        assertEquals(previewCare, shown)
        assertEquals(true, state.page.stale?.offline)
    }
}
