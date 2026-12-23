package com.fernandocorreia.khepri.feature.settings.ui.edit

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `SettingsTests`, for the load-edit-save card every settings page uses. */
class EditableTest {
    private val refused = AppError.Refused("name_taken", "That name is taken.")

    @Test
    fun `tracks changes against what the server has`() {
        var card = Editable<String>()
        assertFalse(card.hasChanges)
        card = card.loaded(Outcome.Ok("Ana"))
        assertFalse(card.hasChanges)
        card = card.edit { "Ana Moreira" }
        assertTrue(card.hasChanges)
        card = card.edit { "Ana" }
        assertFalse(card.hasChanges)
    }

    @Test
    fun `a refused save keeps the edit and says why`() {
        var card = Editable<String>().loaded(Outcome.Ok("Ana")).edit { "Ana Moreira" }.sending()
        assertTrue(card.saving)
        card = card.saved(Outcome.Err(refused))
        assertEquals("Ana Moreira", card.value)
        assertEquals("Ana", card.saved)
        assertEquals(refused, card.error)
        assertFalse(card.saving)
        assertTrue(card.hasChanges)
    }

    @Test
    fun `a stored save shows the server's copy and clears the reason`() {
        val card =
            Editable<String>()
                .loaded(Outcome.Ok("Ana"))
                .edit { "ana moreira " }
                .saved(Outcome.Err(refused))
                .saved(Outcome.Ok("Ana Moreira"))
        assertEquals("Ana Moreira", card.value)
        assertFalse(card.hasChanges)
        assertNull(card.error)
    }

    @Test
    fun `only an empty card fails to load, and a failed reload keeps what is shown`() {
        val offline = AppError.Network(interrupted = false)
        assertEquals(offline, Editable<String>().loaded(Outcome.Err(offline)).error)
        val shown = Editable<String>().loaded(Outcome.Ok("Ana")).edit { "Ana M" }
        assertEquals(shown, shown.loaded(Outcome.Err(offline)))
    }

    @Test
    fun `an edit before anything loaded changes nothing`() {
        assertEquals(Editable<String>(), Editable<String>().edit { "Ana" })
    }
}
