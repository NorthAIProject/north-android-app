package com.fernandocorreia.khepri.core.health.background

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fernandocorreia.khepri.core.common.HealthSyncEnd
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.health.sync.SyncRuns
import com.fernandocorreia.khepri.core.model.Outcome
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** iOS `HealthBackgroundDelivery`, by the clock: Health Connect wakes nobody when something is new. */
@HiltWorker
internal class HealthSyncWorker
@AssistedInject
constructor(@Assisted context: Context, @Assisted parameters: WorkerParameters, private val sync: BackgroundSync) :
    CoroutineWorker(context, parameters) {
    /** Never a failure or a retry: the next hour is one. */
    override suspend fun doWork(): Result {
        sync.run()
        return Result.success()
    }
}

/** One background run. */
internal class BackgroundSync
@Inject
constructor(private val signedIn: SignedInState, private val runs: SyncRuns, private val work: HealthWork) {
    suspend fun run() {
        // The system may have started the process for this, and the session is only now being read.
        val account = withTimeoutOrNull(SESSION_LIMIT) { signedIn.account.first { it != null } }
        // Nobody is signed in, or it cannot be told: the next sync with the app in front keeps the work again.
        if (account == null) return work.cancel()
        val end = runs.sync(inBackground = true)
        // The one it joined was begun with the app in front, and the person has left since.
        if (end == Outcome.Ok(HealthSyncEnd.Interrupted)) runs.sync(inBackground = true)
    }

    private companion object {
        val SESSION_LIMIT = 30.seconds
    }
}
