package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.note

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.AddNote
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LibraryWrites
import com.fernandocorreia.khepri.feature.wellbeing.ui.FakeKnowledge
import com.fernandocorreia.khepri.feature.wellbeing.ui.ModelTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class NoteViewModelTest : ModelTest() {
    private val repository = FakeKnowledge()
    private val saved = SavedStateHandle()

    private fun model() =
        NoteViewModel(AddNote(repository, LibraryWrites(bus, immediateAccountWrites())), navigator, saved)

    @Test
    fun `a note needs a title and a text, and closes the sheet once it is in`() {
        val model = model()
        model.onEvent(NoteEvent.Title("Knee "))
        model.onEvent(NoteEvent.Save)
        assertFalse(model.state.value.save.canSave)
        model.onEvent(NoteEvent.Text("On stairs.\n"))
        repository.refusal = offline
        model.onEvent(NoteEvent.Save)
        advance()
        assertEquals(offline, model.state.value.error)
        assertEquals(emptyList<Route>(), navigator.closed)

        repository.refusal = null
        model.onEvent(NoteEvent.Save)
        advance()
        assertEquals(List(2) { "note Knee: On stairs." }, repository.asked)
        assertEquals(listOf<Route>(Sheet.WriteNote), navigator.closed)
    }

    @Test
    fun `what was written survives process death`() {
        model().onEvent(NoteEvent.Title("Knee"))
        model().onEvent(NoteEvent.Text("On stairs."))
        assertEquals(NoteUiState("Knee", "On stairs."), model().state.value)
    }

    @Test
    fun `a text too long to be kept is still sent`() {
        val model = model()
        val long = "a".repeat(100_001)
        model.onEvent(NoteEvent.Title("Knee"))
        model.onEvent(NoteEvent.Text("On stairs."))
        model.onEvent(NoteEvent.Text(long))
        assertEquals("", model().state.value.text)
        model.onEvent(NoteEvent.Save)
        advance()
        assertEquals(listOf("note Knee: $long"), repository.asked)
    }
}
