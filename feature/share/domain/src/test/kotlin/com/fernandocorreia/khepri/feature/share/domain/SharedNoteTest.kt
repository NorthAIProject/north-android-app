package com.fernandocorreia.khepri.feature.share.domain

import com.fernandocorreia.khepri.feature.share.domain.model.SharedItem
import com.fernandocorreia.khepri.feature.share.domain.model.SharedNote
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SharedNoteTest {
    private val link = "https://example.com/a"

    @Test
    fun `a note has the link, the text and the reason, in that order`() {
        val note = SharedNote(SharedItem(link, "", "How to squat"), "Squats", "Why it matters: my knees")
        assertEquals("$link\n\nHow to squat\n\nWhy it matters: my knees", note.body)
        assertEquals("Squats\n\n$link\n\nHow to squat\n\nWhy it matters: my knees", note.inboxText)
    }

    @Test
    fun `what is not there leaves no gap`() {
        assertEquals(link, SharedNote(SharedItem(link, "", ""), "Squats", why = null).body)
        assertEquals("Slept badly", SharedNote(SharedItem(null, "", "Slept badly"), " ", why = " ").inboxText)
    }

    @Test
    fun `a title that is the link is not sent twice`() {
        assertEquals(link, SharedNote(SharedItem(link, "", ""), " $link ", why = null).inboxText)
    }

    @Test
    fun `a long text is sent whole`() {
        val text = "a".repeat(5000)
        assertEquals(text, SharedNote(SharedItem(null, "", text), "", why = null).inboxText)
    }
}
