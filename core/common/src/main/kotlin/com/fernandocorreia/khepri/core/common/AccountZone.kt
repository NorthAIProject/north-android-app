package com.fernandocorreia.khepri.core.common

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** The time zone of the signed-in account, which is the one the server counts its days in. */
public interface AccountZone {
    /** Null while nobody is signed in, and until the server has said it once. */
    public val zone: ZoneId?
}

/** [clock] in the zone of the [account], read on every call; in its own while the account's is not known. */
public class AccountZoneClock(private val clock: Clock, private val account: () -> ZoneId?) : Clock() {
    override fun getZone(): ZoneId = account() ?: clock.zone

    override fun withZone(zone: ZoneId): Clock = clock.withZone(zone)

    override fun instant(): Instant = clock.instant()
}
