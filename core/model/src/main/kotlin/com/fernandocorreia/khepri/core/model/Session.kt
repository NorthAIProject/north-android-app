package com.fernandocorreia.khepri.core.model

import java.time.Instant

/**
 * @property onboarded the server has said this account finished onboarding, so a launch can open the app before it
 *   answers again
 */
public data class Session(
    val token: String,
    val userId: String,
    val expiresAt: Instant,
    val onboarded: Boolean = false,
) {
    override fun toString(): String = "Session(userId=$userId, expiresAt=$expiresAt)"
}
