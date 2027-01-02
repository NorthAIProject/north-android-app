package com.fernandocorreia.khepri.feature.widgets.data.repository

import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.widgets.data.local.StoredGlance
import com.fernandocorreia.khepri.feature.widgets.data.local.StoredMood
import com.fernandocorreia.khepri.feature.widgets.data.local.toGlance
import com.fernandocorreia.khepri.feature.widgets.data.local.toHeld
import com.fernandocorreia.khepri.feature.widgets.data.local.toStored
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import com.fernandocorreia.khepri.feature.widgets.domain.repository.WidgetRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Beside the cached answers, so it is the signed-in account's alone and goes with the session. */
internal class WidgetRepositoryImpl @Inject constructor(private val snapshots: AccountSnapshots) : WidgetRepository {
    override fun glance(): Flow<Glance?> = snapshots.observe(GLANCE).map { it?.value }

    override suspend fun keep(glance: Glance): Outcome<Unit> =
        snapshots.refresh(GLANCE, fetch = { Outcome.Ok(glance.toStored()) })

    override suspend fun forgetDay() = snapshots.forget(GLANCE.key)

    override fun mood(): Flow<HeldMood?> = snapshots.observe(MOOD).map { it?.value }

    override suspend fun hold(mood: HeldMood?) {
        if (mood == null) snapshots.forget(MOOD.key)
        else snapshots.refresh(MOOD, fetch = { Outcome.Ok(mood.toStored()) })
    }

    private companion object {
        val GLANCE = Snapshot("widget.glance", StoredGlance.serializer(), StoredGlance::toGlance)
        val MOOD = Snapshot("widget.mood", StoredMood.serializer(), StoredMood::toHeld)
    }
}
