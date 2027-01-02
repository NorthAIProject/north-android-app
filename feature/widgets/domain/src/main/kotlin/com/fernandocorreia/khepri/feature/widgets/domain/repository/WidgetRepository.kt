package com.fernandocorreia.khepri.feature.widgets.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import kotlinx.coroutines.flow.Flow

/**
 * What the widgets draw from with the app closed. On disk, for the signed-in account alone: it goes with the session.
 */
interface WidgetRepository {
    fun glance(): Flow<Glance?>

    suspend fun keep(glance: Glance): Outcome<Unit>

    /**
     * A [keep] at the same moment, as after a tap, may be forgotten with it: the widgets then wait for the next read.
     */
    suspend fun forgetDay()

    fun mood(): Flow<HeldMood?>

    /** Null lets go of it. */
    suspend fun hold(mood: HeldMood?)
}
