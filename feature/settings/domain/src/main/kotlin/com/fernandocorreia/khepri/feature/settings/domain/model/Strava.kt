package com.fernandocorreia.khepri.feature.settings.domain.model

import java.time.Instant

/**
 * Strava's connection. Not [configured]: this server has no Strava. [unavailable]: the server could not read the
 * connection, so nothing may offer Connect, which would replace one that works. [lastSyncError] is absent after a sync
 * that worked.
 */
data class StravaStatus(
    val configured: Boolean,
    val connected: Boolean,
    val syncPending: Boolean,
    val unavailable: Boolean = false,
    val lastSyncedAt: Instant? = null,
    val lastSyncError: String? = null,
)

/** How Strava's sign-in ended, from the `result` the server puts on `khepri://fitness/strava`. */
enum class StravaConnectResult {
    Connected,
    Cancelled,
    Expired,
    Failed;

    companion object {
        /** Anything this build does not know, or no result at all, reads as failed, as on iOS. */
        fun of(result: String?): StravaConnectResult =
            when (result) {
                "connected" -> Connected
                "cancelled" -> Cancelled
                "expired" -> Expired
                else -> Failed
            }
    }
}
