package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.Outcome
import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** Whether this phone can read Health Connect at all. */
public enum class HealthAvailability {
    Available,

    /** Android 13 and below, without the Health Connect app or with one that is too old. */
    NeedsInstall,
    Unavailable,
}

/** The code of the `AppError.Refused` that says Health Connect itself failed or refused to answer. */
public const val HEALTH_UNREADABLE: String = "health_connect_unreadable"

/** What the last sync that ended well sent. */
public data class HealthSyncReport(val at: Instant, val readings: Int, val workouts: Int)

/** Health Connect for the signed-in account: whether it syncs, and when it last did. */
public data class HealthLink(val enabled: Boolean = false, val lastSync: HealthSyncReport? = null)

/** What the person allows now, which they can change in Health Connect at any time. */
public data class HealthAccess(
    /** At least one kind of data may be read. */
    val anythingAllowed: Boolean,
    /** This version uses something of Health Connect the person was never asked about. */
    val hasNewKinds: Boolean,
    /** Whether it may also sync while the app is closed; null on a phone that cannot. */
    val inBackground: Boolean? = null,
)

/** How a sync ended, when nothing failed. */
public enum class HealthSyncEnd {
    Done,

    /** It is switched off, nobody is signed in, or this phone has no Health Connect. */
    Off,

    /** On, but everything was taken away in Health Connect. The last sync stays where it was. */
    NothingAllowed,

    /** The person left the app while it read. Nothing was sent, and the next one reads the same days. */
    Interrupted,
}

/**
 * Health Connect as the app's screens see it. The system's own permission screen is opened with `rememberHealthAsk`
 * (`:core:ui`), for the permissions [wanted] names; its end goes to [answered].
 */
public interface HealthConnection {
    /** Asked again each time: the person may install Health Connect while the app is open. */
    public val availability: HealthAvailability

    public val link: Flow<HealthLink>

    public suspend fun access(): Outcome<HealthAccess>

    /** Every permission this version uses on this phone. */
    public fun wanted(): Set<String>

    /**
     * The person has been through the system's permission screen. Remembers what they were asked, and with [switchOn]
     * switches the sync on if anything is allowed; false when nothing is. Reading on the phone is not consent to send:
     * only a screen that says it syncs switches it on.
     */
    public suspend fun answered(switchOn: Boolean): Outcome<Boolean>

    /** The onboarding wizard is about to open the system's screen: what to ask for. */
    public suspend fun askInOnboarding(): Set<String>

    /**
     * [answered] in the onboarding wizard, for the account being onboarded. Switches the sync on only if something was
     * allowed since [askInOnboarding]: what the phone allowed before was somebody else's yes, and with all of it
     * allowed Android shows no screen at all. The first sync begins when the wizard ends.
     */
    public suspend fun answeredInOnboarding(userId: String): Outcome<Unit>

    /** Sends what is new. A sync already running is joined, not repeated, and it outlives the caller. */
    public suspend fun sync(): Outcome<HealthSyncEnd>

    /**
     * The app came forward, or somebody signed in: sends what is new, if it is on. Returns at once, and tells no
     * screen, since they are loading at that moment anyway.
     */
    public fun refresh()

    /** Stops syncing. What was sent stays on the server. */
    public suspend fun stop(): Outcome<Unit>

    /** Deletes every reading Health Connect sent, then stops. Workouts stay in the activity history. */
    public suspend fun stopAndDelete(): Outcome<Unit>
}
