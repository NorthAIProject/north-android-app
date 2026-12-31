package com.fernandocorreia.khepri.feature.crews.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewChannel
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewRole
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAuthor
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageKind
import com.fernandocorreia.khepri.feature.crews.domain.model.MessagePage
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageQuote
import com.fernandocorreia.khepri.feature.crews.domain.model.NewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.NotifyLevel
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.domain.model.ReactionCount
import com.fernandocorreia.khepri.feature.crews.domain.model.ReportReason
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewMessagesRepository.Companion.TERMS_REQUIRED
import com.fernandocorreia.khepri.feature.crews.domain.repository.PageCursor
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** iOS `CrewChatServiceTests`: every path and body, and the contract's golden responses. */
@RunWith(AndroidJUnit4::class)
class CrewChatRepositoriesTest : CrewsDataTest() {
    @Test
    fun `the space maps its golden`() = runTest {
        answer(golden("crew-space"))
        val expected =
            CrewSpace(
                crew = Crew(CREW, "Morning runners", 2, "https://kheprios.com/i/c/q8w3n5k2ht"),
                myRole = CrewRole.Admin,
                notify = NotifyLevel.Mentions,
                mutedUntil = Instant.parse("2026-10-21T18:00:00Z"),
                channels =
                    listOf(
                        CrewChannel(GENERAL, "general", isDefault = true, unread = 4, mentions = 1),
                        CrewChannel("dddddddd-dddd-dddd-dddd-dddddddddddd", "legs"),
                    ),
            )
        assertEquals(Outcome.Ok(expected), space.space(CREW))
        assertEquals("GET /api/v1/crews/$CREW/space", sent())
    }

    @Test
    fun `a newer server's role, notifications and kind of channel do not lose the space`() = runTest {
        val newer =
            golden("crew-space")
                .replace("\"myRole\": \"admin\"", "\"myRole\": \"coach\"")
                .replace("\"notify\": \"mentions\"", "\"notify\": \"digest\"")
                .replaceFirst("\"kind\": \"text\"", "\"kind\": \"voice\"")
        answer(newer)
        val read = (space.space(CREW) as Outcome.Ok).value
        assertEquals(CrewRole.Member, read.myRole)
        assertEquals(NotifyLevel.All, read.notify)
        assertEquals(listOf("legs"), read.channels.map { it.name })
    }

    @Test
    fun `a page maps its golden`() = runTest {
        answer(golden("crew-messages"))
        val ana = MessageAuthor("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", "Ana")
        val welcome = "Welcome to #general. Say hi \u2014 everyone in the crew can read this channel."
        val expected =
            listOf(
                CrewMessage(id(1), 1, GENERAL, MessageKind.System, welcome, null, sentAt = at("07:30")),
                CrewMessage(
                    id = id(2),
                    seq = 2,
                    channelId = GENERAL,
                    kind = MessageKind.Text,
                    body = "@leo 5k at 7?",
                    author = ana,
                    replyTo = MessageQuote("", "", isAvailable = false),
                    mentionsMe = true,
                    reactions =
                        listOf(
                            ReactionCount(Reaction.Fire, 2, isMine = true),
                            ReactionCount(Reaction.Clap, 1, isMine = false),
                        ),
                    isPinned = true,
                    isEdited = true,
                    sentAt = at("07:31"),
                ),
                CrewMessage(
                    id = id(3),
                    seq = 3,
                    channelId = GENERAL,
                    kind = MessageKind.Text,
                    body = "",
                    author = ana,
                    replyTo = MessageQuote("Ana", "@leo 5k at 7?", isAvailable = true),
                    isDeleted = true,
                    sentAt = at("07:32"),
                ),
            )
        assertEquals(Outcome.Ok(MessagePage(expected, true)), messages.page(CREW, GENERAL, PageCursor.Newest))
        assertEquals("GET /api/v1/crews/$CREW/channels/$GENERAL/messages", sent())
    }

    @Test
    fun `history and catching up each send their cursor`() = runTest {
        answer("""{"messages":[]}""")
        messages.page(CREW, GENERAL, PageCursor.Before(7))
        assertEquals("GET /api/v1/crews/$CREW/channels/$GENERAL/messages?before=7", sent())
        answer("""{"messages":[]}""")
        assertEquals(
            Outcome.Ok(MessagePage(emptyList(), false)),
            messages.page(CREW, GENERAL, PageCursor.After(9)),
        )
        assertEquals("GET /api/v1/crews/$CREW/channels/$GENERAL/messages?after=9", sent())
    }

    @Test
    fun `a kind and a reaction from a newer server keep the message`() = runTest {
        answer(
            """{"id":"${id(4)}","seq":4,"kind":"poll","author":{"id":"x","handle":"leo"},
              "reactions":[{"emoji":"rocket","count":3},{"emoji":"eyes","count":0},{"emoji":"heart","count":1}]}"""
        )
        val message = (messages.message(CREW, id(4)) as Outcome.Ok).value
        assertEquals("GET /api/v1/crews/$CREW/messages/${id(4)}", sent())
        assertEquals(MessageKind.Unknown, message.kind)
        assertEquals("leo", message.author?.name)
        assertEquals(listOf(ReactionCount(Reaction.Heart, 1, isMine = false)), message.reactions)
    }

    @Test
    fun `a message is posted under the id its writer gave it`() = runTest {
        answer("""{"id":"${id(5)}","seq":5,"kind":"text","body":"Hi"}""", code = 201)
        messages.send(CREW, GENERAL, NewMessage(CLIENT, "Hi", replyToId = id(2)))
        assertEquals(
            "POST /api/v1/crews/$CREW/channels/$GENERAL/messages " +
                """{"body":"Hi","replyToId":"${id(2)}","clientId":"$CLIENT"}""",
            sent(),
        )
    }

    @Test
    fun `the rules not yet accepted, and a suspension, are told apart by their code`() = runTest {
        listOf(TERMS_REQUIRED, "suspended").forEach { code ->
            answer("""{"error":{"message":"No.","code":"$code"}}""", code = 403)
            assertEquals(
                Outcome.Err(AppError.Refused(code, "No.")),
                messages.send(CREW, GENERAL, NewMessage(CLIENT, "Hi", null)),
            )
        }
    }

    @Test
    fun `each change goes to its own place`() = runTest {
        val message = "/api/v1/crews/$CREW/messages/${id(2)}"
        answer("""{"id":"${id(2)}","body":"Six"}""")
        messages.edit(CREW, id(2), "Six")
        assertEquals("""PATCH $message {"body":"Six"}""", sent())
        change("DELETE $message") { messages.delete(CREW, id(2)) }
        change("PUT $message/reactions/fire") { messages.react(CREW, id(2), Reaction.Fire, on = true) }
        change("DELETE $message/reactions/fire") { messages.react(CREW, id(2), Reaction.Fire, on = false) }
        change("PUT $message/pin") { messages.pin(CREW, id(2), on = true) }
        change("DELETE $message/pin") { messages.pin(CREW, id(2), on = false) }
        change("""POST $message/report {"reason":"self_harm"}""") {
            messages.report(CREW, id(2), ReportReason.SelfHarm, note = null)
        }
        change("""POST $message/report {"reason":"spam","note":"Again"}""") {
            messages.report(CREW, id(2), ReportReason.Spam, "Again")
        }
        change("""POST /api/v1/crews/$CREW/channels/$GENERAL/read {"seq":9}""") {
            messages.markRead(CREW, GENERAL, 9)
        }
        change("POST /api/v1/moderation/terms") { messages.acceptTerms() }
    }

    @Test
    fun `pins are a list of their own`() = runTest {
        answer("""{"messages":[{"id":"${id(2)}","seq":2,"kind":"text","body":"Hi"}]}""")
        assertEquals(listOf(id(2)), (messages.pins(CREW, GENERAL) as Outcome.Ok).value.map { it.id })
        assertEquals("GET /api/v1/crews/$CREW/channels/$GENERAL/pins", sent())
    }

    @Test
    fun `a mute is sent with its end, and lifted by saying none`() = runTest {
        val place = "PUT /api/v1/crews/$CREW/notifications"
        change("""$place {"notify":"none","mutedUntil":"2026-10-21T18:00:00.000Z"}""") {
            space.setNotify(CREW, NotifyLevel.Nothing, Instant.parse("2026-10-21T18:00:00Z"))
        }
        change("""$place {"notify":"all"}""") { space.setNotify(CREW, NotifyLevel.All, null) }
    }

    private fun id(n: Int) = "10000000-0000-0000-0000-00000000000$n"

    private fun at(time: String): Instant = Instant.parse("2026-10-20T$time:00Z")

    private companion object {
        const val CLIENT = "20000000-0000-0000-0000-000000000001"
    }
}
