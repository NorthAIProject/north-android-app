package com.fernandocorreia.khepri.core.session

import com.fernandocorreia.khepri.core.common.AccountZone
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.OnboardingGateway
import com.fernandocorreia.khepri.core.common.SessionGateway
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.datastore.SessionStore
import com.fernandocorreia.khepri.core.model.AccountProfile
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.Session
import java.io.IOException
import java.time.DateTimeException
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Owns the app phase. Every transition runs under one lock in the application scope, so a 401 that arrives while the
 * account loads, or several 401s at once, sign out exactly once, and cancelling the caller (a screen that a sign-out
 * cleaner tears down) never leaves a transition half done. A session past its `expiresAt` is kept: a 401 is the only
 * expiry signal.
 */
// AccountStateNeedsCleaner: the session itself, not data of an account; it runs the cleaners, sets the phase and clears
// the account and its profile at sign-out. TooManyFunctions: every phase change takes its one private lock.
@Suppress("AccountStateNeedsCleaner", "TooManyFunctions")
@Singleton
public class SessionManager
@Inject
constructor(
    private val store: SessionStore,
    private val remote: SessionRemote,
    signal: UnauthorizedSignal,
    private val cleaners: Set<@JvmSuppressWildcards SignOutCleaner>,
    @ApplicationScope private val scope: CoroutineScope,
    private val accountWork: AccountWork,
) : SessionGateway, SignedInState, SessionReading, OnboardingGateway, AccountZone {
    private val lock = Mutex()
    private val current = MutableStateFlow<AppPhase>(AppPhase.Launching)
    private val accountFlow = MutableStateFlow<String?>(null)

    /** The stored session, once it is read or saved; null after sign-out. */
    @Volatile private var session: Session? = null

    /** The account `/me` sent to onboarding; set only with that phase, cleared by any other. Read off the lock. */
    @Volatile private var profile: AccountProfile? = null

    public val phase: StateFlow<AppPhase> = current.asStateFlow()
    override val account: StateFlow<String?> = accountFlow.asStateFlow()
    override val outlook: Flow<SessionOutlook> = current.map { it.outlook() }.distinctUntilChanged()

    /** One this device does not know counts as none. */
    override val zone: ZoneId?
        get() =
            session?.timezone?.let {
                try {
                    ZoneId.of(it)
                } catch (expected: DateTimeException) {
                    null
                }
            }

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            signal.events.collect { signOut(SignOutReason.Unauthorized) }
        }
    }

    /**
     * Reads the stored session and chooses the phase. An account known to have finished onboarding opens at once on
     * what is stored, offline included, and is checked behind it; any other waits for the server.
     */
    public suspend fun start(): Unit = transition { restore() }

    /** A sign-in screen finished: keep the session, then load the account. */
    override suspend fun signedIn(session: Session): Outcome<Unit> = transition {
        // Work a screen started after the last sign-out must not run under this account's token.
        accountWork.end()
        val saved =
            try {
                store.write(session)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") expected: Exception) {
                false
            }
        if (saved) {
            this.session = session
            settle(remote.account())
        }
        if (saved) Outcome.Ok(Unit) else Outcome.Err(AppError.Locked)
    }

    public suspend fun signOut(reason: SignOutReason): Unit = transition { endSession(reason) }

    override fun onboardingProfile(): AccountProfile? = profile

    override fun answersKept(userId: String): Boolean = onboarding(userId) && session?.onboarded == true

    override suspend fun answersSaved(userId: String): Unit = transition {
        if (onboarding(userId)) remember(onboarded = true)
    }

    override suspend fun onboardingDone(userId: String): Unit = transition {
        if (onboarding(userId)) {
            remember(onboarded = true)
            moveTo(AppPhase.SignedIn)
        }
    }

    /** A wizard call is for this session's account only: one left over from a previous account is dropped. */
    private fun onboarding(userId: String): Boolean = current.value == AppPhase.Onboarding && session?.userId == userId

    /** From `Locked`, reads the store again; from `Failed`, reloads the account. Otherwise does nothing. */
    public suspend fun retry(): Unit = transition {
        when (current.value) {
            AppPhase.Locked -> restore()
            is AppPhase.Failed -> settle(remote.account())
            else -> Unit
        }
    }

    private suspend fun <T> transition(block: suspend () -> T): T = scope.async { lock.withLock { block() } }.await()

    private suspend fun restore() {
        val stored =
            try {
                store.read()
            } catch (expected: IOException) {
                return moveTo(AppPhase.Locked)
            }
        session = stored
        if (stored == null) return moveTo(AppPhase.SignedOut)
        if (stored.onboarded) {
            moveTo(AppPhase.SignedIn)
            scope.launch { checkAccount(stored) }
        } else {
            moveTo(AppPhase.Launching)
            settle(remote.account())
        }
    }

    /**
     * Asks the server about the account already on screen, without holding the lock, so a sign-out never waits for it.
     * No answer leaves the app open; an answer about a session that has since ended is dropped.
     */
    private suspend fun checkAccount(asked: Session) {
        val answer = remote.account()
        transition { if (session === asked && current.value == AppPhase.SignedIn) settle(answer) }
    }

    /** Chooses the phase from the answer to `/me`. No answer is `Failed`, unless the app is already open. */
    private suspend fun settle(answer: Outcome<AccountCheck>) {
        when (answer) {
            is Outcome.Ok -> {
                remember(onboarded = answer.value.onboarded, timezone = answer.value.timezone)
                if (answer.value.onboarded) {
                    moveTo(AppPhase.SignedIn)
                } else {
                    profile = answer.value.profile // before the phase, so the wizard finds it when it opens
                    moveTo(AppPhase.Onboarding)
                }
            }
            is Outcome.Err ->
                when (val error = answer.error) {
                    is AppError.Unauthorized -> endSession(SignOutReason.Unauthorized)
                    AppError.Locked -> moveTo(AppPhase.Locked)
                    else -> if (current.value != AppPhase.SignedIn) moveTo(AppPhase.Failed(error))
                }
        }
    }

    /** Best effort: if it is not saved, the next launch waits for the server, as it does for a new account. */
    private suspend fun remember(onboarded: Boolean, timezone: String? = session?.timezone) {
        val updated = session?.copy(onboarded = onboarded, timezone = timezone)?.takeIf { it != session } ?: return
        session = updated
        bestEffort { store.write(updated) }
    }

    /**
     * The server steps of an explicit sign-out share one budget: on a dead network the user is signed out locally after
     * it, and the token stays valid on the server until it expires. iOS waits for the request instead.
     */
    private suspend fun endSession(reason: SignOutReason) {
        if (current.value == AppPhase.SignedOut) return
        accountWork.end()
        if (reason == SignOutReason.Explicit) {
            withTimeoutOrNull(SERVER_STEPS_MS) {
                cleaners.forEach { bestEffort { it.beforeLogout() } }
                bestEffort { remote.logout() }
            }
        }
        bestEffort { store.clear() }
        session = null
        profile = null // before the cleaners, with the account
        // Before the cleaners: a write that checks the account after this finds none, and one that checked before is
        // wiped by them. Not earlier, or navigation resets under the signed-in screen during the server steps.
        accountFlow.value = null
        cleaners.forEach { bestEffort { it.afterLogout(reason) } }
        moveTo(AppPhase.SignedOut)
    }

    private fun moveTo(phase: AppPhase) {
        if (phase != AppPhase.Onboarding) profile = null
        current.value = phase
        accountFlow.value =
            when {
                phase == AppPhase.SignedIn -> session?.userId
                // A Locked over an open app keeps its account; one at launch has no session to read.
                phase == AppPhase.Locked && accountFlow.value != null -> accountFlow.value
                // The server sent an open app back to onboarding: the same account, its screens wait behind it.
                phase == AppPhase.Onboarding && accountFlow.value == session?.userId -> accountFlow.value
                else -> null
            }
    }

    private companion object {
        const val SERVER_STEPS_MS = 5_000L
    }
}

private fun AppPhase.outlook(): SessionOutlook =
    when (this) {
        AppPhase.Launching -> SessionOutlook.Reading
        AppPhase.Locked,
        is AppPhase.Failed -> SessionOutlook.Unavailable
        AppPhase.SignedOut -> SessionOutlook.SignedOut
        AppPhase.Onboarding -> SessionOutlook.Onboarding
        AppPhase.SignedIn -> SessionOutlook.SignedIn
    }

private suspend fun bestEffort(step: suspend () -> Unit) {
    try {
        step()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") expected: Exception) {
        Unit
    }
}
