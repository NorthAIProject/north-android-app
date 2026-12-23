package com.fernandocorreia.khepri.core.session

import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.TokenUnreadableException
import com.fernandocorreia.khepri.core.datastore.SessionStore
import com.fernandocorreia.khepri.core.model.AccountProfile
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.Session
import com.fernandocorreia.khepri.core.model.map
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred

internal val session = Session("t0ken", "u1", Instant.parse("2030-01-01T00:00:00Z"))

internal class Journal {
    val entries = mutableListOf<String>()

    operator fun plusAssign(entry: String) {
        entries += entry
    }
}

internal class FakeStore(private val journal: Journal, var stored: Session? = null) : SessionStore {
    var locked = false
    var readFailure: Exception? = null
    var writeFailure: Exception? = null

    override suspend fun read(): Session? {
        if (locked) throw TokenUnreadableException()
        readFailure?.let { throw it }
        return stored
    }

    override suspend fun write(session: Session) {
        writeFailure?.let { throw it }
        journal += "write"
        stored = session
    }

    override suspend fun clear() {
        journal += "clear"
        stored = null
    }
}

internal class FakeRemote(private val journal: Journal, private val store: FakeStore) : SessionRemote {
    var me: Outcome<Boolean> = Outcome.Ok(true)
    var profile = AccountProfile("u1", "Alex")
    var timezone: String? = null

    /** Holds the answer to `me` back until it is completed. */
    var meGate: CompletableDeferred<Unit>? = null
    var logoutFails = false
    var logoutHangs = false

    override suspend fun account(): Outcome<AccountCheck> {
        journal += "me"
        val answer = me
        val sent = profile
        meGate?.await()
        return answer.map { AccountCheck(onboarded = it, profile = sent, timezone = timezone) }
    }

    override suspend fun logout(): Outcome<Unit> {
        journal += "logout(token=${store.stored?.token})"
        if (logoutHangs) kotlinx.coroutines.awaitCancellation()
        if (logoutFails) error("network down")
        return Outcome.Err(AppError.Network(interrupted = false))
    }
}

internal class RecordingCleaner(
    private val name: String,
    private val journal: Journal,
    private val phase: () -> AppPhase,
    private val failBefore: Boolean = false,
    private val onAfter: () -> Unit = {},
) : SignOutCleaner {
    override suspend fun beforeLogout() {
        journal += "before:$name"
        if (failBefore) error("push unregister failed")
    }

    override suspend fun afterLogout(reason: SignOutReason) {
        journal += "after:$name:$reason:${phase()::class.simpleName}"
        onAfter()
    }
}
