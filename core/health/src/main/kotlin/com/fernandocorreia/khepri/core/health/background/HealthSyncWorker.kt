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
internal class BackgroundSync @Inject constructor(private val signedIn: SignedInState, private val runs: SyncRuns) {
    suspend fun run() {
        // The system may have started the process for this, and the session is only now being read. Without an account
        // it stays on the schedule: a session that cannot be read yet looks the same as nobody signed in, and a
        // sign-out cancels the work itself.
        withTimeoutOrNull(SESSION_LIMIT) { signedIn.account.first { it != null } } ?: return
        val end = runs.sync(inBackground = true)
        // The one it joined was begun with the app in front, and the person has left since.
        if (end == Outcome.Ok(HealthSyncEnd.Interrupted)) runs.sync(inBackground = true)
    }

    private companion object {
        val SESSION_LIMIT = 30.seconds
    }
}
