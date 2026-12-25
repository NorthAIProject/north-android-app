package com.fernandocorreia.khepri.core.common

import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Keeps the app's process running while a request finishes after the person looks away (iOS `BackgroundActivity`).
 * Android freezes a cached app within seconds, and a coach reply, an approved plan or an upload often takes longer.
 */
public interface BackgroundGrace {
    /** Runs [work] holding a grace named [name], let go exactly once however [work] ends. [work] runs in place. */
    public suspend fun <T> run(name: String, work: suspend () -> T): T

    /** True when a grace has been held without a break since [since]: the process cannot have been frozen. */
    public fun heldSince(since: Instant): Boolean
}

/** The names of the graces a notification words its own way; any other reads as the coach's. */
public object GraceNames {
    /** Reading a plan out of a file: up to five minutes, of which a short service covers about three. */
    public const val PLAN_READ: String = "Plan import"

    /** Saving a plan read from a file. */
    public const val PLAN_SAVE: String = "Plan save"

    /** Building a plan from the training intake: up to a minute. */
    public const val PLAN_CREATE: String = "Training plan"

    /** Building a meal plan with the coach: up to a minute. */
    public const val MEAL_PLAN_BUILD: String = "Meal plan"

    /** Saving a progress check with its photos, or having photos read. */
    public const val PROGRESS_CHECK: String = "Progress check"

    /** Sending the end of a workout, and the sets still to go. */
    public const val WORKOUT: String = "Workout"
}

/** Asks for the service that keeps the process running. The service stops itself once nothing holds a grace. */
public fun interface GraceStarter {
    /** False when the device has no short services or Android refuses the start (the app is not in front). */
    public fun start(name: String): Boolean
}

/** Counts the work holding a grace; the service watches [holders] and stops at zero, or at its own timeout. */
@Singleton
public class GraceKeeper @Inject constructor(private val starter: GraceStarter, private val clock: Clock) :
    BackgroundGrace {
    @Suppress("AccountStateNeedsCleaner") // Requests in flight on this device, not account data; each lets go itself.
    private val count = MutableStateFlow(0)
    public val holders: StateFlow<Int> = count.asStateFlow()

    private val lock = Any()
    @Suppress("AccountStateNeedsCleaner") // When the service began keeping the process; device state.
    private var heldFrom: Instant? = null

    override suspend fun <T> run(name: String, work: suspend () -> T): T {
        // Counted and marked before the start: a service starting now never sees zero, and a refusal it reports
        // (expired) lands after the mark, not before it.
        count.update { it + 1 }
        val began = synchronized(lock) { if (heldFrom == null) clock.instant().also { heldFrom = it } else null }
        try {
            if (!starter.start(name)) synchronized(lock) { if (began != null && heldFrom == began) heldFrom = null }
            return work()
        } finally {
            release()
        }
    }

    override fun heldSince(since: Instant): Boolean =
        synchronized(lock) { heldFrom?.let { !it.isAfter(since) } == true }

    /**
     * The service ran out of time (a short service lasts about 3 minutes): the grace is over for everyone holding it.
     */
    public fun expired() {
        synchronized(lock) { heldFrom = null }
    }

    private fun release() {
        synchronized(lock) {
            count.update { it - 1 }
            if (count.value == 0) heldFrom = null
        }
    }
}
