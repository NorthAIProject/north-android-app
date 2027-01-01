package com.fernandocorreia.khepri.feature.crews.domain

import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewRole
import com.fernandocorreia.khepri.feature.crews.domain.model.Mentions
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction.Block
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction.Copy
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction.Delete
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction.Edit
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction.Pin
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction.React
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction.Reply
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction.Report
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAction.Unpin
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAuthor
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageBody
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageKind
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.domain.model.actions
import com.fernandocorreia.khepri.feature.crews.domain.model.moderation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** iOS `CrewMessageRowTests`; its scroll cases are the screen's. */
class MessageRulesTest {
    private fun message(author: String? = "leo", kind: MessageKind = MessageKind.Text) =
        CrewMessage("m1", 1, "ch", kind, "Hi", author?.let { MessageAuthor(it, it) })

    @Test
    fun `every key has its glyph, and one from a newer server has none`() {
        val keys = listOf("fire", "muscle", "clap", "heart", "laugh", "hundred", "trophy", "eyes")
        assertEquals(keys, Reaction.entries.map { it.key })
        assertEquals(Reaction.Fire, Reaction.of("fire"))
        assertNull(Reaction.of("rocket"))
    }

    @Test
    fun `a member reports and blocks somebody else, and edits and deletes their own`() {
        assertEquals(listOf(React, Reply, Copy, Report, Block), message().actions("me", CrewRole.Member))
        assertEquals(listOf(React, Reply, Copy, Edit, Delete), message("me").actions("me", CrewRole.Member))
    }

    @Test
    fun `whoever runs the crew also pins, and deletes anybody's`() {
        val pinned = message("me").copy(isPinned = true)
        listOf(CrewRole.Owner, CrewRole.Admin).forEach { role ->
            assertEquals(listOf(React, Reply, Copy, Pin, Delete, Report, Block), message().actions("me", role))
            assertEquals(listOf(React, Reply, Copy, Edit, Unpin, Delete), pinned.actions("me", role))
        }
    }

    @Test
    fun `a message whose author is gone is not answered, reported or blocked`() {
        assertEquals(listOf(React, Copy), message(null).actions("me", CrewRole.Member))
    }

    @Test
    fun `a deleted message, the crew's own and an unknown kind offer nothing`() {
        val none = emptyList<MessageAction>()
        assertEquals(none, message("me").copy(isDeleted = true).actions("me", CrewRole.Owner))
        assertEquals(none, message(null, MessageKind.System).actions("me", CrewRole.Owner))
        assertEquals(none, message(kind = MessageKind.Unknown).actions("me", CrewRole.Owner))
    }

    @Test
    fun `a pin offers to report and block, on others' only`() {
        assertEquals(
            listOf(Report, Block),
            message().copy(isPinned = true).moderation("me", CrewRole.Owner),
        )
        assertEquals(emptyList<MessageAction>(), message("me").moderation("me", CrewRole.Owner))
    }

    @Test
    fun `a mention begins a word and is 3 to 20 long`() {
        fun found(body: String) = Mentions.runs(body).map(body::substring)
        assertEquals(listOf("@leo", "@ana_runs"), found("@leo and (@ana_runs) at 7"))
        assertEquals(emptyList<String>(), found("write to ana@example.com, @al or @@leo"))
        assertEquals(emptyList<String>(), found("@" + "a".repeat(21)))
    }

    @Test
    fun `a body is cut at 4000 characters and never through one`() {
        val limit = "🔥".repeat(MessageBody.MAX)
        assertEquals(limit, MessageBody.capped(limit))
        assertEquals(limit, MessageBody.capped(limit + "🔥"))
        assertEquals("Hi", MessageBody.capped("Hi"))
    }
}
