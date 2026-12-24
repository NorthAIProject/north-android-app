package com.fernandocorreia.khepri.feature.wellbeing.ui.journal

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LoadJournal
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.WriteJournalEntry
import com.fernandocorreia.khepri.feature.wellbeing.ui.FakeJournal
import com.fernandocorreia.khepri.feature.wellbeing.ui.ModelTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class JournalViewModelTest : ModelTest() {
    private val repository = FakeJournal()
    private val saved = SavedStateHandle()

    private fun writing() =
        WriteEntryViewModel(WriteJournalEntry(repository, bus, immediateAccountWrites()), navigator, saved)

    @Test
    fun `the page reads again when an entry is written, and keeps what it has when that fails`() {
        val model = JournalViewModel(LoadJournal(repository), navigator, clock, bus)
        watch(model.state)
        assertEquals(1, repository.reads)

        repository.refusal = offline
        bus.changed(DataScope.Journal)
        advance()
        assertEquals(2, repository.reads)
        assertEquals(previewJournal, (model.state.value.page.content as Loadable.Content).value)
        assertTrue(model.state.value.page.stale?.offline == true)
    }

    @Test
    fun `an entry goes with its mood only when asked, and closes the sheet`() {
        val model = writing()
        model.onEvent(WriteEntryEvent.Content("  Rest day.\n"))
        model.onEvent(WriteEntryEvent.WithMood(true))
        model.onEvent(WriteEntryEvent.Mood(5))
        model.onEvent(WriteEntryEvent.WithMood(false))
        model.onEvent(WriteEntryEvent.Save)
        advance()
        assertEquals(listOf<Pair<String, Int?>>("Rest day." to null), repository.written)
        assertEquals(listOf<Route>(Sheet.WriteJournal), navigator.closed)
        assertEquals(listOf(DataScope.Journal), bus.emitted)
    }

    @Test
    fun `a refused entry stays in the sheet, and can be sent again`() {
        val model = writing()
        repository.refusal = AppError.FieldValidation("Too long.", emptyMap())
        model.onEvent(WriteEntryEvent.Content("Long"))
        model.onEvent(WriteEntryEvent.WithMood(true))
        model.onEvent(WriteEntryEvent.Save)
        model.onEvent(WriteEntryEvent.Save)
        advance()
        assertEquals(listOf<Pair<String, Int?>>("Long" to 3), repository.written)
        assertEquals(repository.refusal, model.state.value.error)
        assertEquals("Long", model.state.value.content)
        assertTrue(model.state.value.save.canSave)
        assertEquals(emptyList<Route>(), navigator.closed)
    }

    @Test
    fun `nothing but space is no entry, and what was written survives process death`() {
        val model = writing()
        model.onEvent(WriteEntryEvent.Content(" \n"))
        assertFalse(model.state.value.save.canSave)
        model.onEvent(WriteEntryEvent.Content("Half a thought"))
        model.onEvent(WriteEntryEvent.WithMood(true))
        model.onEvent(WriteEntryEvent.Mood(1))
        assertEquals(WriteEntryUiState("Half a thought", withMood = true, mood = 1), writing().state.value)
    }
}
