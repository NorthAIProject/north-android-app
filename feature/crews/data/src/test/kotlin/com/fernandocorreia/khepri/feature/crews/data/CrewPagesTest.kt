package com.fernandocorreia.khepri.feature.crews.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.UnreadCounts
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewLiveEvent
import com.fernandocorreia.khepri.feature.crews.domain.model.ReportReason
import com.fernandocorreia.khepri.feature.crews.domain.repository.PageCursor
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** What stays on the phone of the crews, and what must not. */
@RunWith(AndroidJUnit4::class)
class CrewPagesTest : CrewsDataTest() {
    private suspend fun readAll() {
        answer(golden("crews"))
        crews.crews()
        answer(golden("crew-space"))
        space.space(CREW)
        answer(golden("crew-messages"))
        messages.page(CREW, GENERAL, PageCursor.Newest)
        repeat(3) { sent() }
    }

    private suspend fun list() = crews.observe().first()?.value?.map { it.name }

    /** Waits for what happens on another thread. */
    private suspend fun eventually(isTrue: suspend () -> Boolean) =
        withTimeout(5_000) {
            while (!isTrue()) delay(5)
        }

    private suspend fun assertKept(crew: Boolean, page: Boolean) {
        assertEquals(crew, space.stored(CREW) != null)
        assertEquals(page, messages.stored(CREW, GENERAL) != null)
    }

    @Test
    fun `the list, a crew and a channel's newest page are there without a network`() =
        runBlocking<Unit> {
            assertKept(crew = false, page = false)
            readAll()
            server.close()
            assertEquals(listOf("Morning runners"), list())
            assertEquals("Morning runners", space.stored(CREW.uppercase())?.crew?.name)
            assertEquals(3, messages.stored(CREW, GENERAL)?.messages?.size)
            assertEquals(true, space.space(CREW) is Outcome.Err)
            assertKept(crew = true, page = true)
        }

    @Test
    fun `history is not kept in the newest page's place`() =
        runBlocking<Unit> {
            readAll()
            answer("""{"messages":[]}""")
            messages.page(CREW, GENERAL, PageCursor.Before(1))
            answer("""{"messages":[]}""")
            messages.page(CREW, GENERAL, PageCursor.After(3))
            assertEquals(3, messages.stored(CREW, GENERAL)?.messages?.size)
        }

    @Test
    fun `what came after the newest page is kept with it, unless something is missing between`() =
        runBlocking<Unit> {
            readAll()
            answer("""{"messages":[${message(4, "four")}]}""")
            messages.page(CREW, GENERAL, PageCursor.After(3))
            assertEquals(listOf(1L, 2L, 3L, 4L), messages.stored(CREW, GENERAL)?.messages?.map { it.seq })
            answer("""{"messages":[${message(9, "nine")}]}""")
            messages.page(CREW, GENERAL, PageCursor.After(8))
            assertEquals(4, messages.stored(CREW, GENERAL)?.messages?.size)
        }

    @Test
    fun `a message somebody deleted is deleted in the kept page, and one hidden from you takes the page away`() =
        runBlocking<Unit> {
            readAll()
            answer("""{"id":"$THIRD","seq":3,"channelId":"$GENERAL","kind":"text","deleted":true}""")
            messages.message(CREW, THIRD)
            assertEquals(true, messages.stored(CREW, GENERAL)?.messages?.last()?.isDeleted)
            answer("""{"error":{"code":"not_found","message":"Not found."}}""", code = 404)
            messages.message(CREW, THIRD)
            assertKept(crew = true, page = false)
        }

    @Test
    fun `a page asked for before the sign-out is not kept for the next account`() =
        runBlocking<Unit> {
            server.enqueue(
                MockResponse.Builder()
                    .addHeader("Content-Type", "application/json")
                    .body(golden("crew-messages"))
                    .headersDelay(500, TimeUnit.MILLISECONDS)
                    .build()
            )
            val page = async(Dispatchers.Default) { messages.page(CREW, GENERAL, PageCursor.Newest) }
            sent()
            account.value = null
            pages.afterLogout(SignOutReason.Explicit)
            account.value = LEO
            assertEquals(true, page.await() is Outcome.Ok)
            assertKept(crew = false, page = false)
        }

    @Test
    fun `a report and a block wherever it was made drop every crew and page, not the list`() =
        runBlocking<Unit> {
            readAll()
            server.enqueue(MockResponse.Builder().code(204).build())
            messages.report(CREW, "m", ReportReason.Spam, null)
            assertKept(crew = false, page = false)
            readAll()
            bus.changed(DataScope.Social)
            eventually { messages.stored(CREW, GENERAL) == null }
            assertKept(crew = false, page = false)
            assertNotNull(list())
        }

    @Test
    fun `a page asked for before a report is not kept after it`() =
        runBlocking<Unit> {
            server.enqueue(
                MockResponse.Builder()
                    .addHeader("Content-Type", "application/json")
                    .body(golden("crew-messages"))
                    .headersDelay(500, TimeUnit.MILLISECONDS)
                    .build()
            )
            val page = async(Dispatchers.Default) { messages.page(CREW, GENERAL, PageCursor.Newest) }
            sent()
            pages.forgetAll()
            assertEquals(3, (page.await() as Outcome.Ok).value.messages.size)
            assertKept(crew = false, page = false)
        }

    @Test
    fun `a message you deleted takes the crew's pages with it`() =
        runBlocking<Unit> {
            readAll()
            server.enqueue(MockResponse.Builder().code(204).build())
            messages.delete(CREW, "m")
            assertKept(crew = true, page = false)
        }

    @Test
    fun `a crew you left goes, one you took somebody else out of stays`() =
        runBlocking<Unit> {
            readAll()
            server.enqueue(MockResponse.Builder().code(204).build())
            crews.remove(CREW, LEO)
            assertKept(crew = true, page = true)
            server.enqueue(MockResponse.Builder().code(204).build())
            crews.remove(CREW, ANA)
            assertKept(crew = false, page = false)
        }

    @Test
    fun `a crew you were taken out of goes however it is found out`() =
        runBlocking<Unit> {
            readAll()
            answer("""{"error":{"code":"not_found","message":"Not found."}}""", code = 404)
            assertEquals(true, (space.space(CREW) as Outcome.Err).error is AppError.NotFound)
            assertKept(crew = false, page = false)
            readAll()
            answer("""{"crews":[]}""")
            crews.crews()
            assertKept(crew = false, page = false)
            readAll()
            server.enqueue(
                MockResponse.Builder()
                    .addHeader("Content-Type", "text/event-stream")
                    .body("data: {\"type\":\"removed\",\"crewId\":\"$CREW\",\"userId\":\"$ANA\"}\n\n")
                    .build()
            )
            withTimeout(5_000) { space.live(CREW).first { it is CrewLiveEvent.Removed } }
            assertKept(crew = false, page = false)
        }

    @Test
    fun `the pages of channels that are no more go`() =
        runBlocking<Unit> {
            readAll()
            answer(golden("crew-messages"))
            messages.page(CREW, "old", PageCursor.Newest)
            assertNotNull(messages.stored(CREW, "old"))
            answer(golden("crew-space"))
            space.space(CREW)
            assertNull(messages.stored(CREW, "old"))
            assertKept(crew = true, page = true)
        }

    @Test
    fun `the counts are the server's, a failure keeps them and nobody has none`() =
        runBlocking<Unit> {
            count(4)
            assertEquals(UnreadCounts(4, mapOf(CREW to 4)), unread.counts.value)
            answer("""{"error":{"code":"internal","message":"No."}}""", code = 500)
            unread.refresh()
            assertEquals("GET /api/v1/crews/unread", sent())
            assertEquals(4, unread.counts.value.total)
            unread.afterLogout(SignOutReason.Explicit)
            assertEquals(UnreadCounts(), unread.counts.value)
            account.value = null
            unread.refresh()
            assertNull(server.takeRequest(200, TimeUnit.MILLISECONDS))
        }

    @Test
    fun `an answer from before you left does not count the crew again`() =
        runBlocking<Unit> {
            count(4)
            server.enqueue(counts(5).newBuilder().headersDelay(300, TimeUnit.MILLISECONDS).build())
            unread.refresh()
            sent()
            pages.leave(CREW)
            assertEquals(UnreadCounts(), unread.counts.value)
            delay(600)
            assertEquals(UnreadCounts(), unread.counts.value)
        }

    @Test
    fun `leaving a crew while the counts are asked for asks for the others' again`() =
        runBlocking<Unit> {
            count(4)
            server.enqueue(counts(5).newBuilder().headersDelay(300, TimeUnit.MILLISECONDS).build())
            unread.refresh()
            sent()
            answer("""{"crews":[{"crewId":"$GENERAL","unread":2}],"total":2}""")
            pages.leave(CREW)
            eventually { unread.counts.value == UnreadCounts(2, mapOf(GENERAL to 2)) }
        }

    @Test
    fun `it asks once the server knows what was read`() =
        runBlocking<Unit> {
            server.enqueue(MockResponse.Builder().code(204).headersDelay(300, TimeUnit.MILLISECONDS).build())
            server.enqueue(counts(1))
            val read = async(Dispatchers.Default) { messages.markRead(CREW, GENERAL, 9) }
            assertEquals("""POST /api/v1/crews/$CREW/channels/$GENERAL/read {"seq":9}""", sent())
            unread.refresh()
            assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS))
            read.await()
            assertEquals("GET /api/v1/crews/unread", sent())
        }

    private suspend fun count(unread: Int) {
        server.enqueue(counts(unread))
        this.unread.refresh()
        sent()
        eventually { this.unread.counts.value.total == unread }
    }

    private fun message(seq: Int, body: String) =
        """{"id":"10000000-0000-0000-0000-00000000000$seq","seq":$seq,"channelId":"$GENERAL","kind":"text",""" +
            """"body":"$body","author":{"id":"$LEO","name":"Leo"},"createdAt":"2026-10-20T08:00:00Z"}"""

    private fun counts(unread: Int) =
        MockResponse.Builder()
            .addHeader("Content-Type", "application/json")
            .body("""{"crews":[{"crewId":"$CREW","unread":$unread,"mentions":1}],"total":$unread}""")
            .build()

    private companion object {
        const val THIRD = "10000000-0000-0000-0000-000000000003"
    }
}
