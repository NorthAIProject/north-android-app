package com.fernandocorreia.khepri.feature.widgets.domain.repository

import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import kotlinx.coroutines.flow.Flow

/**
 * What the widgets draw from with the app closed. On disk, for the signed-in account alone: it goes with the session.
 */
interface WidgetRepository {
    fun glance(): Flow<Glance?>

    suspend fun keep(glance: Glance)

    fun mood(): Flow<HeldMood?>

    /** Null lets go of it. */
    suspend fun hold(mood: HeldMood?)
}
