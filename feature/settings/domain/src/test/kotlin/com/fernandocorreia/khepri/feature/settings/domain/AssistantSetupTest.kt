package com.fernandocorreia.khepri.feature.settings.domain

import com.fernandocorreia.khepri.feature.settings.domain.model.AssistantSetup
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `AssistantSetupTests`. */
class AssistantSetupTest {
    private val url = "https://kheprios.com/mcp"

    @Test
    fun `the message names Rumosol, the URL and where the key goes`() {
        val message = AssistantSetup.message(url)
        assertTrue(message.contains("custom connector named Rumosol"))
        assertTrue(message.contains("streamable HTTP at https://kheprios.com/mcp."))
        assertTrue(message.contains("\"Authorization: Bearer <key>\""))
        assertTrue(message.contains("secure credential prompt"))
    }

    @Test
    fun `the message never carries a key`() {
        val message = AssistantSetup.message(url)
        assertFalse(message.contains("nk_"))
        assertFalse(message.contains("PASTE_YOUR_KEY"))
        assertFalse(message.contains("\n"))
    }

    @Test
    fun `prefers the server's message and falls back to the template`() {
        assertEquals("from server", AssistantSetup.of(url, "from server").message)
        val template = AssistantSetup.message(url)
        assertEquals(template, AssistantSetup.of(url, null).message)
        assertEquals(template, AssistantSetup.of(url, "").message)
    }

    @Test
    fun `shares the message only`() {
        val setup = AssistantSetup.of(url)
        assertEquals(setup.message, setup.shareText)
        assertFalse(setup.shareText.contains("nk_"))
    }

    @Test
    fun `the guide link says it came from the app`() {
        assertEquals("https://kheprios.com/connect?from=app", AssistantSetup.GUIDE_URL)
    }
}
