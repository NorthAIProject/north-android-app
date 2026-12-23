package com.fernandocorreia.khepri.feature.settings.data.remote

import com.fernandocorreia.khepri.core.api.model.StravaConnectDto
import com.fernandocorreia.khepri.core.api.model.StravaStatusDto
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaStatus

internal fun StravaStatusDto.toStravaStatus(): StravaStatus =
    StravaStatus(
        configured = configured,
        connected = connected,
        syncPending = syncPending,
        unavailable = unavailable == true,
        lastSyncedAt = lastSyncedAt,
        lastSyncError = lastSyncError?.takeIf { it.isNotBlank() },
    )

/** Only an `https` address may open in the browser; anything else is an invalid response. */
internal fun StravaConnectDto.toAuthorizeUrl(): String {
    require(authorizeUrl.startsWith("https://")) { "Strava's sign-in is not an https address" }
    return authorizeUrl
}
