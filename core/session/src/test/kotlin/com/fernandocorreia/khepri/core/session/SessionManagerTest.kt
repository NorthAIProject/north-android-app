package com.fernandocorreia.khepri.core.session

import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.model.AccountProfile
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SessionManagerTest {
    private val journal = Journal()
    private val store = FakeStore(journal, stored = session)
    private val remote = FakeRemote(journal, store)
    private val signal = UnauthorizedSignal()
    private var failBefore = false
    private var onAfterPush: () -> Unit = {}

    private lateinit var accountWork: AccountWork

    private fun TestScope.manager(): SessionManager {
        accountWork = AccountWork(backgroundScope)
        lateinit var manager: SessionManager
        val phase = { manager.phase.value }
        manager =
            SessionManager(
                store,
                remote,
                signal,
                setOf(
                    RecordingCleaner("push", journal, phase, failBefore, onAfter = { onAfterPush() }),
                    RecordingCleaner("tabs", journal, phase),
                ),
                backgroundScope,
                accountWork,
            )
        return manager
    }

    @Test
    fun `no session is signed out`() = runTest {
        store.stored = null
        val manager = manager()
        manager.start()
        assertEquals(AppPhase.SignedOut, manager.phase.value)
        assertEquals(emptyList<String>(), journal.entries)
    }

    @Test
    fun `a stored session lands on onboarding or signed in`() = runTest {
        remote.me = Outcome.Ok(false)
        val manager = manager()
        manager.start()
        assertEquals(AppPhase.Onboarding, manager.phase.value)
        remote.me = Outcome.Ok(true)
        manager.start()
        assertEquals(AppPhase.SignedIn, manager.phase.value)
    }

    @Test
    fun `the app is launching until the server says who is signed in`() = runTest {
        val gate = CompletableDeferred<Unit>().also { remote.meGate = it }
        val manager = manager()
        assertEquals(AppPhase.Launching, manager.phase.value)
        backgroundScope.launch { manager.start() }
        runCurrent()
        assertEquals(listOf("me"), journal.entries)
        assertEquals(AppPhase.Launching, manager.phase.value)
        gate.complete(Unit)
        runCurrent()
        assertEquals(AppPhase.SignedIn, manager.phase.value)
    }

    @Test
    fun `what is known of the session is being read, then signed in, then signed out`() = runTest {
        val gate = CompletableDeferred<Unit>().also { remote.meGate = it }
        val manager = manager()
        val seen = mutableListOf<SessionOutlook>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { manager.outlook.collect(seen::add) }
        backgroundScope.launch { manager.start() }
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        manager.signOut(SignOutReason.Explicit)
        assertEquals(listOf(SessionOutlook.Reading, SessionOutlook.SignedIn, SessionOutlook.SignedOut), seen)
    }

    @Test
    fun `a session that cannot be used now is not signed out`() = runTest {
        remote.me = Outcome.Err(AppError.Network(interrupted = false))
        val offline = manager()
        offline.start()
        assertEquals(SessionOutlook.Unavailable, offline.outlook.first())
        store.locked = true
        val locked = manager()
        locked.start()
        assertEquals(AppPhase.Locked, locked.phase.value)
        assertEquals(SessionOutlook.Unavailable, locked.outlook.first())
    }

    @Test
    fun `an account still in the wizard is known as such`() = runTest {
        remote.me = Outcome.Ok(false)
        val manager = manager()
        manager.start()
        assertEquals(SessionOutlook.Onboarding, manager.outlook.first())
    }

    @Test
    fun `a network error on me is Failed and retry recovers`() = runTest {
        remote.me = Outcome.Err(AppError.Network(interrupted = false))
        val manager = manager()
        manager.start()
        assertEquals(AppPhase.Failed(AppError.Network(interrupted = false)), manager.phase.value)
        remote.me = Outcome.Ok(true)
        manager.retry()
        assertEquals(AppPhase.SignedIn, manager.phase.value)
    }

    @Test
    fun `an account known to be onboarded opens before the server answers`() = runTest {
        store.stored = session.copy(onboarded = true)
        remote.meGate = CompletableDeferred()
        val manager = manager()
        manager.start()
        runCurrent()
        assertEquals(AppPhase.SignedIn, manager.phase.value)
        assertEquals(session.userId, manager.account.value)
        assertEquals(listOf("me"), journal.entries)
        remote.meGate?.complete(Unit)
        runCurrent()
        assertEquals(AppPhase.SignedIn, manager.phase.value)
        assertEquals(listOf("me"), journal.entries)
    }

    @Test
    fun `the account's time zone is kept for a launch with no answer, and goes with the session`() = runTest {
        remote.timezone = "Europe/Lisbon"
        val first = manager()
        first.start()
        assertEquals(ZoneId.of("Europe/Lisbon"), first.zone)
        remote.me = Outcome.Err(AppError.Network(interrupted = false))
        val second = manager()
        second.start()
        runCurrent()
        assertEquals(ZoneId.of("Europe/Lisbon"), second.zone)
        second.signOut(SignOutReason.Explicit)
        assertNull(second.zone)
    }

    @Test
    fun `a time zone this device does not know is none`() = runTest {
        store.stored = session.copy(onboarded = true, timezone = "Mars/Olympus_Mons")
        remote.me = Outcome.Err(AppError.Network(interrupted = false))
        val manager = manager()
        manager.start()
        assertNull(manager.zone)
    }

    @Test
    fun `offline or a failing server keeps an onboarded account open`() = runTest {
        store.stored = session.copy(onboarded = true)
        for (error in listOf(AppError.Network(interrupted = false), AppError.Server(503, null, null))) {
            remote.me = Outcome.Err(error)
            val manager = manager()
            manager.start()
            runCurrent()
            assertEquals(AppPhase.SignedIn, manager.phase.value)
        }
    }

    @Test
    fun `the check behind an open app signs out, locks or goes back to onboarding`() = runTest {
        val outcomes =
            mapOf(
                Outcome.Err(AppError.Unauthorized(null)) to AppPhase.SignedOut,
                Outcome.Err(AppError.Locked) to AppPhase.Locked,
                Outcome.Ok(false) to AppPhase.Onboarding,
            )
        for ((answer, phase) in outcomes) {
            store.stored = session.copy(onboarded = true)
            remote.me = answer
            val manager = manager()
            manager.start()
            runCurrent()
            assertEquals(phase, manager.phase.value)
        }
        assertEquals(session, store.stored, "onboarding is forgotten")
    }

    @Test
    fun `finishing onboarding is remembered with the session, and not for the next one`() = runTest {
        val manager = manager()
        manager.start()
        assertEquals(session.copy(onboarded = true), store.stored)
        manager.signOut(SignOutReason.Explicit)
        remote.me = Outcome.Err(AppError.Network(interrupted = false))
        manager.signedIn(session)
        assertEquals(AppPhase.Failed(AppError.Network(interrupted = false)), manager.phase.value)
    }

    @Test
    fun `an onboarded flag that cannot be saved still opens the app`() = runTest {
        store.writeFailure = IllegalStateException("keystore")
        val manager = manager()
        manager.start()
        assertEquals(AppPhase.SignedIn, manager.phase.value)
    }

    @Test
    fun `sign-out does not wait for the check, and its late answer does not touch the next session`() = runTest {
        store.stored = session.copy(onboarded = true)
        remote.me = Outcome.Err(AppError.Unauthorized(null))
        val gate = CompletableDeferred<Unit>().also { remote.meGate = it }
        val manager = manager()
        manager.start()
        runCurrent()
        manager.signOut(SignOutReason.Explicit)
        assertEquals(AppPhase.SignedOut, manager.phase.value)
        remote.meGate = null
        remote.me = Outcome.Ok(true)
        manager.signedIn(session)
        gate.complete(Unit)
        runCurrent()
        assertEquals(AppPhase.SignedIn, manager.phase.value)
        assertEquals(session.copy(onboarded = true), store.stored)
    }

    @Test
    fun `a locked store waits, keeps the session, and retry recovers`() = runTest {
        store.locked = true
        val manager = manager()
        manager.start()
        assertEquals(AppPhase.Locked, manager.phase.value)
        assertEquals(session, store.stored)
        manager.retry()
        assertEquals(AppPhase.Locked, manager.phase.value)
        store.locked = false
        manager.retry()
        assertEquals(AppPhase.SignedIn, manager.phase.value)
        assertFalse("clear" in journal.entries)
    }

    @Test
    fun `retry does nothing while signed in`() = runTest {
        val manager = manager()
        manager.start()
        journal.entries.clear()
        manager.retry()
        assertEquals(emptyList<String>(), journal.entries)
    }

    @Test
    fun `signing in writes the session then loads the account`() = runTest {
        store.stored = null
        remote.me = Outcome.Ok(false)
        val manager = manager()
        manager.start()
        assertEquals(Outcome.Ok(Unit), manager.signedIn(session))
        assertEquals(listOf("write", "me"), journal.entries)
        assertEquals(AppPhase.Onboarding, manager.phase.value)
    }

    @Test
    fun `a 401 signal clears locally without calling the server`() = runTest {
        val manager = manager()
        manager.start()
        journal.entries.clear()
        signal.post()
        runCurrent()
        assertEquals(
            listOf("clear", "after:push:Unauthorized:SignedIn", "after:tabs:Unauthorized:SignedIn"),
            journal.entries,
        )
        assertEquals(AppPhase.SignedOut, manager.phase.value)
    }

    @Test
    fun `two signals together sign out once`() = runTest {
        val manager = manager()
        manager.start()
        journal.entries.clear()
        signal.post()
        signal.post()
        runCurrent()
        signal.post()
        runCurrent()
        assertEquals(1, journal.entries.count { it == "clear" })
        assertEquals(AppPhase.SignedOut, manager.phase.value)
    }

    @Test
    fun `a 401 on me signs out`() = runTest {
        remote.me = Outcome.Err(AppError.Unauthorized("expired"))
        val manager = manager()
        manager.start()
        assertEquals(AppPhase.SignedOut, manager.phase.value)
        assertNull(store.stored)
    }

    @Test
    fun `explicit sign-out runs in order`() = runTest {
        val manager = manager()
        manager.start()
        journal.entries.clear()
        manager.signOut(SignOutReason.Explicit)
        assertEquals(
            listOf(
                "before:push",
                "before:tabs",
                "logout(token=t0ken)",
                "clear",
                "after:push:Explicit:SignedIn",
                "after:tabs:Explicit:SignedIn",
            ),
            journal.entries,
        )
        assertEquals(AppPhase.SignedOut, manager.phase.value)
    }

    @Test
    fun `failing server steps do not stop the local clear`() = runTest {
        failBefore = true
        remote.logoutFails = true
        val manager = manager()
        manager.start()
        manager.signOut(SignOutReason.Explicit)
        assertNull(store.stored)
        assertEquals(AppPhase.SignedOut, manager.phase.value)
    }

    @Test
    fun `an expired expiresAt does not sign out by itself`() = runTest {
        store.stored = session.copy(expiresAt = Instant.parse("2020-01-01T00:00:00Z"))
        val manager = manager()
        manager.start()
        assertEquals(AppPhase.SignedIn, manager.phase.value)
    }

    @Test
    fun `a Locked over an open app keeps the account, so its screens are there after the unlock`() = runTest {
        store.stored = session.copy(onboarded = true)
        remote.me = Outcome.Err(AppError.Locked)
        val manager = manager()
        manager.start()
        runCurrent()
        assertEquals(AppPhase.Locked, manager.phase.value)
        assertEquals(session.userId, manager.account.value)
    }

    @Test
    fun `an open app sent back to onboarding keeps the account, and one that starts there has none`() = runTest {
        store.stored = session.copy(onboarded = true)
        remote.me = Outcome.Ok(false)
        val open = manager()
        open.start()
        runCurrent()
        assertEquals(AppPhase.Onboarding, open.phase.value)
        assertEquals(session.userId, open.account.value)

        store.stored = session
        val fresh = manager()
        fresh.start()
        runCurrent()
        assertEquals(AppPhase.Onboarding, fresh.phase.value)
        assertNull(fresh.account.value)
    }

    @Test
    fun `onboarding keeps the profile the server sent`() = runTest {
        remote.me = Outcome.Ok(false)
        val manager = manager()
        assertNull(manager.onboardingProfile())
        manager.start()
        assertEquals(AppPhase.Onboarding, manager.phase.value)
        assertEquals(AccountProfile("u1", "Alex"), manager.onboardingProfile())
    }

    @Test
    fun `the profile goes with the phase and belongs to the current account`() = runTest {
        remote.me = Outcome.Ok(false)
        val manager = manager()
        manager.start()
        manager.onboardingDone("u1")
        assertNull(manager.onboardingProfile())

        manager.signOut(SignOutReason.Explicit)
        remote.profile = AccountProfile("u2", "Bea")
        manager.signedIn(session.copy(userId = "u2"))
        assertEquals(AccountProfile("u2", "Bea"), manager.onboardingProfile())
        manager.signOut(SignOutReason.Explicit)
        assertNull(manager.onboardingProfile())
    }

    @Test
    fun `saved answers survive an offline relaunch`() = runTest {
        remote.me = Outcome.Ok(false)
        val manager = manager()
        manager.start()
        manager.answersSaved("u1")
        assertEquals(AppPhase.Onboarding, manager.phase.value)
        assertEquals(session.copy(onboarded = true), store.stored)

        remote.me = Outcome.Err(AppError.Network(interrupted = false))
        val relaunched = manager()
        relaunched.start()
        assertEquals(AppPhase.SignedIn, relaunched.phase.value)
    }

    @Test
    fun `answers are kept only for this account, after they were saved, until onboarding ends`() = runTest {
        remote.me = Outcome.Ok(false)
        val manager = manager()
        manager.start()
        assertFalse(manager.answersKept("u1"), "the server sent the account to onboarding without them")
        manager.answersSaved("u1")
        assertTrue(manager.answersKept("u1"))
        assertFalse(manager.answersKept("u2"))
        manager.onboardingDone("u1")
        assertFalse(manager.answersKept("u1"), "outside onboarding")
    }

    @Test
    fun `done remembers the account and opens the tabs on it`() = runTest {
        remote.me = Outcome.Ok(false)
        val manager = manager()
        manager.start()
        assertNull(manager.account.value)
        manager.onboardingDone("u1")
        assertEquals(AppPhase.SignedIn, manager.phase.value)
        assertEquals(session.userId, manager.account.value)
        assertEquals(session.copy(onboarded = true), store.stored)
        assertEquals(listOf("me"), journal.entries.filter { it == "me" })
    }

    @Test
    fun `a call for another account is dropped`() = runTest {
        remote.me = Outcome.Ok(false)
        val manager = manager()
        manager.start()
        manager.answersSaved("u2")
        manager.onboardingDone("u2")
        assertEquals(AppPhase.Onboarding, manager.phase.value)
        assertEquals(session, store.stored)
    }

    @Test
    fun `done and saved do nothing outside onboarding`() = runTest {
        store.stored = null
        val signedOut = manager()
        signedOut.start()
        signedOut.onboardingDone("u1")
        signedOut.answersSaved("u1")
        assertEquals(AppPhase.SignedOut, signedOut.phase.value)
        assertNull(store.stored)

        remote.me = Outcome.Err(AppError.Network(interrupted = false))
        signedOut.signedIn(session)
        signedOut.answersSaved("u1")
        signedOut.onboardingDone("u1")
        assertEquals(AppPhase.Failed(AppError.Network(interrupted = false)), signedOut.phase.value)
        assertEquals(session, store.stored)

        store.stored = session.copy(onboarded = true)
        remote.me = Outcome.Err(AppError.Locked)
        val locked = manager()
        locked.start()
        runCurrent()
        locked.onboardingDone("u1")
        assertEquals(AppPhase.Locked, locked.phase.value)
        assertEquals(session.userId, locked.account.value)

        remote.me = Outcome.Ok(true)
        val open = manager()
        open.start()
        runCurrent()
        open.onboardingDone("u1")
        assertEquals(AppPhase.SignedIn, open.phase.value)
        assertEquals(session.userId, open.account.value)
    }

    @Test
    fun `an open app sent back to onboarding finishes on the same account`() = runTest {
        store.stored = session.copy(onboarded = true)
        remote.me = Outcome.Ok(false)
        val manager = manager()
        val accounts = mutableListOf<String?>()
        backgroundScope.launch { manager.account.collect { accounts += it } }
        manager.start()
        runCurrent()
        assertEquals(AppPhase.Onboarding, manager.phase.value)
        assertEquals(AccountProfile("u1", "Alex"), manager.onboardingProfile())

        manager.answersSaved("u1")
        manager.onboardingDone("u1")
        runCurrent()
        assertEquals(AppPhase.SignedIn, manager.phase.value)
        assertEquals(listOf(null, session.userId), accounts, "never back to null on the way")
        assertEquals(session.copy(onboarded = true), store.stored)
    }

    @Test
    fun `a save behind a sign-out cannot put the session back`() = runTest {
        remote.logoutHangs = true
        remote.me = Outcome.Ok(false)
        val manager = manager()
        manager.start()
        val signOut = launch { manager.signOut(SignOutReason.Explicit) }
        runCurrent()
        val saved = launch { manager.answersSaved("u1") }
        val done = launch { manager.onboardingDone("u1") }
        signOut.join()
        saved.join()
        done.join()
        assertEquals(AppPhase.SignedOut, manager.phase.value)
        assertNull(store.stored)
        assertEquals(listOf("clear"), journal.entries.filter { it == "write" || it == "clear" })
    }

    @Test
    fun `an onboarded flag that cannot be saved still finishes the wizard`() = runTest {
        remote.me = Outcome.Ok(false)
        val manager = manager()
        manager.start()
        store.writeFailure = IllegalStateException("keystore")
        manager.answersSaved("u1")
        assertEquals(AppPhase.Onboarding, manager.phase.value)
        manager.onboardingDone("u1")
        assertEquals(AppPhase.SignedIn, manager.phase.value)
    }

    @Test
    fun `a Locked at launch has no account`() = runTest {
        store.readFailure = java.io.IOException("disk")
        val manager = manager()
        manager.start()
        assertEquals(AppPhase.Locked, manager.phase.value)
        assertNull(manager.account.value)
    }

    @Test
    fun `account is the session's user while the phase is SignedIn`() = runTest {
        val manager = manager()
        assertNull(manager.account.value)
        manager.start()
        assertEquals(session.userId, manager.account.value)
        manager.signOut(SignOutReason.Explicit)
        assertNull(manager.account.value)
    }

    @Test
    fun `cleaners clear memory after the account is gone, so a late write finds no account`() = runTest {
        val manager = manager()
        manager.start()
        var seen: String? = "unset"
        onAfterPush = { seen = manager.account.value }
        manager.signOut(SignOutReason.Explicit)
        assertNull(seen)
        assertEquals(AppPhase.SignedOut, manager.phase.value)
    }

    @Test
    fun `a storage error on launch is Locked, not a crash`() = runTest {
        store.readFailure = java.io.IOException("disk")
        val manager = manager()
        manager.start()
        assertEquals(AppPhase.Locked, manager.phase.value)
        store.readFailure = null
        manager.retry()
        assertEquals(AppPhase.SignedIn, manager.phase.value)
    }

    @Test
    fun `a session that cannot be saved is reported and nothing changes`() = runTest {
        store.stored = null
        store.writeFailure = IllegalStateException("keystore")
        val manager = manager()
        manager.start()
        assertEquals(Outcome.Err(AppError.Locked), manager.signedIn(session))
        assertEquals(AppPhase.SignedOut, manager.phase.value)
        assertFalse("me" in journal.entries)
    }

    @Test
    fun `sign-out finishes even when a cleaner cancels the caller`() = runTest {
        val manager = manager()
        manager.start()
        journal.entries.clear()
        val caller = launch { manager.signOut(SignOutReason.Explicit) }
        onAfterPush = { caller.cancel() }
        caller.join()
        runCurrent()
        assertTrue(caller.isCancelled)
        assertTrue("after:tabs:Explicit:SignedIn" in journal.entries, journal.entries.toString())
        assertEquals(AppPhase.SignedOut, manager.phase.value)
        assertNull(manager.account.value)
    }

    @Test
    fun `account work stops before the session is cleared, and work for the next account runs`() = runTest {
        val manager = manager()
        manager.start()
        accountWork.scope.launch {
            try {
                awaitCancellation()
            } finally {
                journal += "account work stopped"
            }
        }
        runCurrent()
        manager.signOut(SignOutReason.Unauthorized)
        assertTrue(journal.entries.indexOf("account work stopped") < journal.entries.indexOf("clear"))

        manager.signedIn(session)
        var ran = false
        accountWork.scope.launch { ran = true }
        runCurrent()
        assertTrue(ran)
    }

    @Test
    fun `a sign-out whose server never answers still signs out`() = runTest {
        remote.logoutHangs = true
        val manager = manager()
        manager.start()
        manager.signOut(SignOutReason.Explicit)
        assertEquals(AppPhase.SignedOut, manager.phase.value)
        assertNull(store.stored)
    }
}
