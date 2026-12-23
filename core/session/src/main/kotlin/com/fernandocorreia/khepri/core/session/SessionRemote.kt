package com.fernandocorreia.khepri.core.session

import com.fernandocorreia.khepri.core.api.endpoint.AuthApi
import com.fernandocorreia.khepri.core.api.endpoint.MeApi
import com.fernandocorreia.khepri.core.model.AccountProfile
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.core.network.di.ApiServices
import javax.inject.Inject

/** Narrow port over the generated client, so [SessionManager] tests need no HTTP. */
public interface SessionRemote {
    /** GET /me: whether onboarding is complete, and who the account is. */
    public suspend fun account(): Outcome<AccountCheck>

    public suspend fun logout(): Outcome<Unit>
}

/** The answer to `/me`: whether the account finished onboarding, who it is and which time zone it lives in. */
public data class AccountCheck(val onboarded: Boolean, val profile: AccountProfile, val timezone: String? = null)

internal class SessionRemoteImpl @Inject constructor(services: ApiServices) : SessionRemote {
    private val me = services.create<MeApi>()
    private val auth = services.create<AuthApi>()

    override suspend fun account(): Outcome<AccountCheck> =
        apiCall(
            map = {
                AccountCheck(
                    onboarded = !it.user.needsOnboarding,
                    profile = AccountProfile(it.user.id, it.user.displayName),
                    timezone = it.user.timezone,
                )
            }
        ) {
            me.getMe()
        }

    override suspend fun logout(): Outcome<Unit> = apiCallUnit { auth.logOut() }
}
