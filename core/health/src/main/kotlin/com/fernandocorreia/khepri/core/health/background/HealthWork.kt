package com.fernandocorreia.khepri.core.health.background

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import javax.inject.Inject

/** The hourly sync the system runs while the app is closed. */
internal interface HealthWork {
    /** Has it run from now on; one that is there already stays as it is, so another interval needs another name. */
    fun keep()

    fun cancel()
}

/** Never on the main thread: the first call opens WorkManager's own database. */
internal class ScheduledHealthWork @Inject constructor(@ApplicationContext private val context: Context) :
    HealthWork, SignOutCleaner {
    override fun keep() {
        val constraints =
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build()
        val work =
            PeriodicWorkRequestBuilder<HealthSyncWorker>(EVERY)
                .setConstraints(constraints)
                // Kept by a sync that is about to send everything: the next one has nothing to do yet.
                .setInitialDelay(EVERY)
                .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, work)
    }

    override fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }

    /**
     * Whatever the reason: with nobody signed in it has nothing to send. The next sync of an account keeps it again.
     */
    override suspend fun afterLogout(reason: SignOutReason) = cancel()

    private companion object {
        const val NAME = "health-sync"
        val EVERY: Duration = Duration.ofHours(1)
    }
}
