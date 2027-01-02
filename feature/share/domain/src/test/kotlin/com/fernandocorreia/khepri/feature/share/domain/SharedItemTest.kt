package com.fernandocorreia.khepri.feature.share.domain

import com.fernandocorreia.khepri.feature.share.domain.model.SharedItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout

class SharedItemTest {
    @Test
    fun `a page is its link, called by its title`() {
        val page = SharedItem.of("https://example.com/squat", "How to squat")
        assertEquals(SharedItem("https://example.com/squat", "How to squat", ""), page)
        assertEquals("example.com", page.host)
        assertFalse(page.isLoggable)
    }

    @Test
    fun `a headline before its link is the text`() {
        assertEquals(
            SharedItem("https://example.com/a?b=1", "", "How to squat"),
            SharedItem.of("How to squat\nhttps://example.com/a?b=1\n", null),
        )
    }

    @Test
    fun `a headline that is the title already is not said twice`() {
        assertEquals(
            SharedItem("https://example.com/a", "How to squat", ""),
            SharedItem.of("How to squat https://example.com/a", "How to squat"),
        )
    }

    @Test
    fun `the end of a sentence is not part of a link, and its own brackets are`() {
        assertEquals("https://example.com/a", SharedItem.of("Read this (https://example.com/a).", null).link)
        assertEquals(
            "https://example.com/Squat_(exercise)",
            SharedItem.of("https://example.com/Squat_(exercise)", null).link,
        )
    }

    @Test
    fun `a link that only a browser takes is a link`() {
        listOf(
                "https://example.com/a?list=1|2" to "example.com",
                "https://my_gym.example.com/a" to "my_gym.example.com",
                "https://example.com/treino/força?q={a}" to "example.com",
                "HTTPS://Example.com:8443?a" to "Example.com",
                "https://someone@example.com/a" to "example.com",
            )
            .forEach { (link, host) ->
                val item = SharedItem.of("Look: $link", null)
                assertEquals(link, item.link)
                assertEquals(host, item.host)
            }
    }

    @Test
    @Timeout(5)
    fun `a link with no end to its brackets does not hold up the window`() {
        val link = SharedItem.of("https://example.com/a" + ")".repeat(300_000), null).link
        assertEquals("https://example.com/a", link)
    }

    @Test
    fun `of several links none is the one that was shared`() {
        val text = "https://example.com/a or https://example.com/b"
        assertEquals(SharedItem(null, "", text), SharedItem.of(text, null))
    }

    @Test
    fun `what only looks like a link is text`() {
        assertEquals(SharedItem(null, "", "https://"), SharedItem.of("https://", null))
        assertEquals(SharedItem(null, "", "example.com"), SharedItem.of("example.com", null))
    }

    @Test
    fun `a short text can be logged, and a long one only kept`() {
        assertTrue(SharedItem.of(" ran 5k, slept badly ", null).isLoggable)
        assertTrue(SharedItem.of("a".repeat(280), null).isLoggable)
        assertFalse(SharedItem.of("a".repeat(281), null).isLoggable)
    }

    @Test
    fun `without a link or a text there is nothing to keep`() {
        assertTrue(SharedItem.of(null, null).isEmpty)
        assertTrue(SharedItem.of("  ", "A title alone").isEmpty)
        assertFalse(SharedItem.of("  ", "A title alone").isLoggable)
    }
}
