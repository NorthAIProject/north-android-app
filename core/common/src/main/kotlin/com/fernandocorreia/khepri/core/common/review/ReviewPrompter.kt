package com.fernandocorreia.khepri.core.common.review

import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Decides when to ask for a Play rating. iOS `ReviewPrompter`.
 *
 * A success is the coach answering, a saved workout or a logged activity, counted at most once per calendar day (in the
 * clock's zone), so the ask comes after successes on three different days and never in the first 24 hours after this
 * device first met the prompter. A milestone, such as the first saved workout, asks right away, even on day one.
 * Neither asks more than once in 120 days or after the person turned it off in Settings. Play still decides whether its
 * sheet actually shows; the presenter makes the request and answers with [didPrompt] or [skipPrompt]. The record is the
 * device's and stays at sign-out; a prompt that was due is let go, as the screens it was due on leave.
 */
@Singleton
public class ReviewPrompter
@Inject
constructor(private val store: ReviewStore, private val clock: Clock, @ApplicationScope scope: CoroutineScope) :
    SignOutCleaner {
    private val lock = Mutex()
    private val due = MutableStateFlow(false)
    private var pendingMilestone = false

    /** Settings → "Ask me to rate Khepri". On by default. */
    public val enabled: Flow<Boolean> = store.record.map { it.enabled }.distinctUntilChanged()

    /** Set when a success or a milestone makes a prompt due; [didPrompt] and [skipPrompt] clear it. */
    public val promptDue: StateFlow<Boolean> = due.asStateFlow()

    init {
        scope.launch { lock.withLock { store.update(::seen) } }
    }

    public suspend fun setEnabled(on: Boolean) {
        lock.withLock { store.update { seen(it).copy(enabled = on) } }
    }

    /** Something went well: a coach reply, a saved workout, a logged activity. Counts once per calendar day. */
    public suspend fun recordSuccess() {
        lock.withLock {
            val today = LocalDate.ofInstant(clock.instant(), clock.zone)
            val record = store.update { stored ->
                val record = seen(stored)
                if (record.lastCountedDay == today) record
                else record.copy(lastCountedDay = today, successCount = record.successCount + 1)
            }
            due.value = record != null && asks(record)
        }
    }

    /**
     * A first-time or celebratory moment: asks without waiting for the count or the first day. The cooldown and the
     * Settings switch still apply. With [once], it fires at most one time per install, and a milestone the cooldown or
     * the switch holds back still uses up its once.
     */
    public suspend fun recordMilestone(once: String? = null) {
        lock.withLock {
            var fresh = true
            val record = store.update { stored ->
                val record = seen(stored)
                fresh = once == null || once !in record.milestones
                if (once != null && fresh) record.copy(milestones = record.milestones + once) else record
            }
            if (record != null && fresh && allowed(record)) {
                pendingMilestone = true
                due.value = true
            }
        }
    }

    /** The presenter's last check before it asks Play. */
    public suspend fun shouldPrompt(): Boolean = lock.withLock { asks(store.record.first()) }

    /** The review was requested: start counting again from zero. */
    public suspend fun didPrompt() {
        lock.withLock {
            store.update { seen(it).copy(successCount = 0, lastPromptAt = clock.instant()) }
            pendingMilestone = false
            due.value = false
        }
    }

    /** The moment passed (screen left, app in the background): wait for the next success; a milestone is let go. */
    public suspend fun skipPrompt() {
        lock.withLock {
            pendingMilestone = false
            due.value = false
        }
    }

    private fun seen(record: ReviewRecord): ReviewRecord =
        if (record.firstSeenAt == null) record.copy(firstSeenAt = clock.instant()) else record

    override suspend fun afterLogout(reason: SignOutReason): Unit = skipPrompt()

    private fun asks(record: ReviewRecord): Boolean =
        when {
            !allowed(record) -> false
            pendingMilestone -> true
            record.successCount < SUCCESSES_BEFORE_PROMPT -> false
            else ->
                record.firstSeenAt.let { it == null || Duration.between(it, clock.instant()) >= FIRST_SESSION_GUARD }
        }

    private fun allowed(record: ReviewRecord): Boolean =
        record.enabled && record.lastPromptAt.let { it == null || Duration.between(it, clock.instant()) >= COOLDOWN }

    private companion object {
        const val SUCCESSES_BEFORE_PROMPT = 3
        val FIRST_SESSION_GUARD: Duration = Duration.ofHours(24)
        val COOLDOWN: Duration = Duration.ofDays(120)
    }
}
