package com.fernandocorreia.khepri.feature.crews.domain

import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.crews.domain.model.ChannelPlace
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageKind
import com.fernandocorreia.khepri.feature.crews.domain.model.NewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.SendProgress
import com.fernandocorreia.khepri.feature.crews.domain.repository.CrewMessagesRepository
import java.lang.reflect.Proxy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CrewOutboxTest {
    private val general = ChannelPlace("c1", "general")
    private val legs = ChannelPlace("c1", "legs")
    private val server = SlowServer()

    private fun TestScope.outbox() = CrewOutbox(server, backgroundScope)

    @Test
    fun `one channel's messages go one at a time and in order, and hold up no other`() = runTest {
        val outbox = outbox()
        listOf("one", "two", "three").forEach { outbox.post(general, it, null) }
        outbox.post(legs, "squats", null)
        runCurrent()
        assertEquals(listOf("one", "squats"), server.asked)
        server.answer("one")
        runCurrent()
        assertEquals(listOf("one", "squats", "two"), server.asked)
        assertEquals(
            listOf(true, false, false),
            outbox.of(general).first().map { it.progress is SendProgress.Sent },
        )
        assertEquals(listOf("squats"), outbox.of(legs).first().map { it.body })
    }

    @Test
    fun `it is empty for whoever signs in next, whatever answers late`() = runTest {
        val outbox = outbox()
        outbox.post(general, "one", null)
        runCurrent()
        outbox.afterLogout(SignOutReason.entries.first())
        server.answer("one")
        runCurrent()
        assertEquals(emptyList<Any>(), outbox.of(general).first())
    }

    /** Only sends, and each waits for its [answer]. */
    private class SlowServer(
        private val rest: CrewMessagesRepository =
            Proxy.newProxyInstance(
                CrewMessagesRepository::class.java.classLoader,
                arrayOf(CrewMessagesRepository::class.java),
            ) { _, method, _ ->
                error("${method.name} is not asked here")
            } as CrewMessagesRepository
    ) : CrewMessagesRepository by rest {
        val asked = mutableListOf<String>()
        private val gates = mutableMapOf<String, CompletableDeferred<Unit>>()

        fun answer(body: String) = gate(body).complete(Unit)

        private fun gate(body: String) = gates.getOrPut(body, ::CompletableDeferred)

        override suspend fun send(crewId: String, channelId: String, message: NewMessage): Outcome<CrewMessage> {
            asked += message.body
            gate(message.body).await()
            return Outcome.Ok(CrewMessage(message.body, 1, channelId, MessageKind.Text, message.body, null))
        }
    }
}
