package com.fernandocorreia.khepri.core.health.background

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.fernandocorreia.khepri.core.common.SignOutReason
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScheduledHealthWorkTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val work = ScheduledHealthWork(context)

    @Before
    fun start() =
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )

    private fun scheduled(): List<WorkInfo> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork("health-sync").get().filter { !it.state.isFinished }

    @Test
    fun `once an hour, with a connection and enough battery, and once however often it is kept`() {
        work.keep()
        val first = scheduled().single()
        work.keep()
        assertEquals(first.id, scheduled().single().id)
        assertEquals(3_600_000L, first.periodicityInfo?.repeatIntervalMillis)
        assertEquals(3_600_000L, first.initialDelayMillis)
        assertEquals(NetworkType.CONNECTED, first.constraints.requiredNetworkType)
        assertTrue(first.constraints.requiresBatteryNotLow())
    }

    @Test
    fun `cancelled by hand, and by any sign-out`() {
        work.keep()
        work.cancel()
        assertTrue(scheduled().isEmpty())
        SignOutReason.entries.forEach {
            work.keep()
            runBlocking { work.afterLogout(it) }
            assertTrue(scheduled().isEmpty())
        }
    }
}
