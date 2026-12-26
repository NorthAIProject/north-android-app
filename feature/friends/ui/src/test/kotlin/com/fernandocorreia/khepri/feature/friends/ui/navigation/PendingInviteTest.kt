package com.fernandocorreia.khepri.feature.friends.ui.navigation

import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.feature.friends.domain.usecase.RedeemInvite
import com.fernandocorreia.khepri.feature.friends.ui.FakeSocial
import com.fernandocorreia.khepri.feature.friends.ui.FriendsModelTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FakeLinks(vararg waiting: AppDestination) : PendingLinks {
    val kept = waiting.toMutableList()

    override suspend fun put(destination: AppDestination) {
        kept += destination
    }

    override suspend fun waiting(): List<AppDestination> = kept.toList()

    override suspend fun remove(destination: AppDestination) {
        kept -= destination
    }
}

class FakeSession(id: String?) : SignedInState {
    override val account = MutableStateFlow(id)
}

class PendingInviteTest : FriendsModelTest() {
    private val server = FakeSocial()
    private val crew = AppDestination.CrewJoin("crew42")
    private val invite = AppDestination.Invite("k7m2p9qx4r")
    private val links = FakeLinks(crew, invite)
    private val session = FakeSession(null)
    private val account by lazy { CoroutineScope(SupervisorJob() + main.dispatcher) }
    private val sending = InviteBeingSent(links)
    private val invites by lazy {
        PendingInvite(links, RedeemInvite(server, social), sending, session, account, accountScope()).also { settle() }
    }

    @Test
    fun `a link tapped before there was an account is redeemed at sign-in, and the crew's stays`() {
        invites
        assertEquals(emptyList<String>(), server.asked)
        session.account.value = "u1"
        settle()
        assertEquals(listOf("redeem k7m2p9qx4r"), server.asked)
        assertTrue(invites.connected.value)
        assertEquals(listOf<AppDestination>(crew), links.kept)
    }

    @Test
    fun `a code that connected nobody is used up and says nothing`() {
        server.connects = false
        session.account.value = "u1"
        invites
        assertFalse(invites.connected.value)
        assertEquals(listOf<AppDestination>(crew), links.kept)
    }

    @Test
    fun `a code the server never answered waits for the next time`() {
        server.refusal = offline
        session.account.value = "u1"
        invites
        assertTrue(invite in links.kept)
        assertFalse(invites.connected.value)
        server.refusal = null
        invites.redeem()
        settle()
        assertTrue(invites.connected.value)
        assertFalse(invite in links.kept)
    }

    @Test
    fun `a code the server will never take is not sent for ever`() {
        val finals = listOf(AppError.NotFound(null), AppError.Refused("gone", null), AppError.Server(410, null, null))
        val passing =
            listOf(AppError.Server(503, null, null), AppError.Server(429, null, null), AppError.Unauthorized(null))
        invites
        session.account.value = "u1"
        settle()
        (finals + passing).forEach { error ->
            links.kept.clear()
            links.kept += invite
            server.refusal = error
            invites.redeem()
            settle()
            assertEquals(error in passing, invite in links.kept, error.toString())
        }
    }

    private fun signOutWhileSending(reason: SignOutReason) {
        server.gate = CompletableDeferred()
        session.account.value = "u1"
        invites
        account.cancel()
        settle()
        runBlocking { sending.afterLogout(reason) }
    }

    @Test
    fun `signing out while it is sent does not leave it for the next account`() {
        signOutWhileSending(SignOutReason.Explicit)
        assertEquals(listOf<AppDestination>(crew), links.kept)
    }

    @Test
    fun `a session that ended while it was sent leaves it for the next sign-in`() {
        signOutWhileSending(SignOutReason.Unauthorized)
        assertTrue(invite in links.kept)
    }

    @Test
    fun `signing out after an answer leaves a newer link alone`() {
        session.account.value = "u1"
        invites
        links.kept += invite
        runBlocking { sending.afterLogout(SignOutReason.Explicit) }
        assertTrue(invite in links.kept)
    }

    @Test
    fun `asked twice at once, one request goes out`() {
        server.gate = CompletableDeferred()
        session.account.value = "u1"
        invites.redeem()
        settle()
        server.gate?.complete(Unit)
        settle()
        assertEquals(1, server.asked.size)
    }

    @Test
    fun `a newer link that came while one was sent is kept`() {
        server.gate = CompletableDeferred()
        session.account.value = "u1"
        invites
        links.kept[1] = AppDestination.Invite("zzz999aaa1")
        server.gate?.complete(Unit)
        settle()
        assertEquals(listOf(crew, AppDestination.Invite("zzz999aaa1")), links.kept)
    }

    @Test
    fun `the next account is not told of the last one's friend`() {
        session.account.value = "u1"
        assertTrue(invites.connected.value)
        session.account.value = null
        settle()
        assertFalse(invites.connected.value)
    }
}
