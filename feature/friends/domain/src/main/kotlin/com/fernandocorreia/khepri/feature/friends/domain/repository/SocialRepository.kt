package com.fernandocorreia.khepri.feature.friends.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.FeedItem
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.model.SocialOverview

/** Your connections, what you share and what your friends did. Kept nowhere: others may stop sharing. */
interface SocialRepository {
    suspend fun overview(): Outcome<SocialOverview>

    /** Gives the handle as the server kept it: trimmed, in lower case, without its @. Empty takes it away. */
    suspend fun setHandle(handle: String): Outcome<String>

    suspend fun follow(handle: String): Outcome<Unit>

    suspend fun change(personId: String, change: ConnectionChange): Outcome<Unit>

    /** True when it connected you with somebody new; false for a code of your own, a used one or one unknown. */
    suspend fun redeem(code: String): Outcome<Boolean>

    suspend fun sharing(): Outcome<Sharing>

    suspend fun setSharing(sharing: Sharing): Outcome<Unit>

    /** The newest moments. */
    suspend fun feed(): Outcome<List<FeedItem>>

    suspend fun kudos(id: String, given: Boolean): Outcome<Unit>
}
