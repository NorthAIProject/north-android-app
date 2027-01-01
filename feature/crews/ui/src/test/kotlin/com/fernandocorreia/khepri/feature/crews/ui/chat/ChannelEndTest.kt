package com.fernandocorreia.khepri.feature.crews.ui.chat

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `CrewChannelScroll.shouldFollow`. */
class ChannelEndTest {
    private val before = ChannelEnd(seq = 5, isMine = false, outgoing = 0)

    @Test
    fun `a new message is followed from the end, and one of yours from anywhere`() {
        val theirs = before.copy(seq = 6)
        assertTrue(theirs.follows(before, wasAtEnd = true))
        assertFalse(theirs.follows(before, wasAtEnd = false))
        assertTrue(theirs.copy(isMine = true).follows(before, wasAtEnd = false))
    }

    @Test
    fun `what you just wrote is followed, and its failure or a deletion is not`() {
        val writing = before.copy(outgoing = 1)
        assertTrue(writing.follows(before, wasAtEnd = false))
        assertFalse(before.follows(writing, wasAtEnd = false))
        assertFalse(ChannelEnd(seq = 4, isMine = true, outgoing = 0).follows(before, wasAtEnd = false))
        assertFalse(before.follows(before, wasAtEnd = true))
    }
}
