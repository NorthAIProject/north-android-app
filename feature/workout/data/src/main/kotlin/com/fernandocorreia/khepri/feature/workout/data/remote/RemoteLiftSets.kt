package com.fernandocorreia.khepri.feature.workout.data.remote

import com.fernandocorreia.khepri.core.api.endpoint.HorizonApi
import com.fernandocorreia.khepri.core.api.endpoint.LiftsApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.NextSet
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.session.LiftSets
import javax.inject.Inject

internal class RemoteLiftSets @Inject constructor(private val lifts: LiftsApi, private val horizon: HorizonApi) :
    LiftSets {
    override suspend fun last(keys: List<String>): Outcome<Map<String, List<PastSet>>> =
        apiCall(map = { it.toPastSets() }) { lifts.getLastLifts(keys.take(MOST_LAST)) }

    override suspend fun next(keys: List<String>): Outcome<Map<String, NextSet>> {
        // The server splits on commas, so a name holding one cannot be asked for.
        val asked = keys.filter { SEPARATOR !in it }.take(MOST_NEXT)
        return if (asked.isEmpty()) Outcome.Ok(emptyMap())
        else apiCall(map = { it.toNextSets() }) { horizon.getHorizonNextSets(asked.joinToString(SEPARATOR)) }
    }

    override suspend fun log(set: LoggedSet, sessionId: String?): Outcome<String> =
        apiCall(map = { it.id }) { lifts.logLiftSet(set.toInput(sessionId)) }

    override suspend fun delete(id: String): Outcome<Unit> = apiCallUnit { lifts.deleteLiftSet(id) }

    private companion object {
        const val SEPARATOR = ","

        /** The most keys the server takes at once. */
        const val MOST_LAST = 30
        const val MOST_NEXT = 20
    }
}
