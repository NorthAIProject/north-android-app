package com.fernandocorreia.khepri

import android.content.pm.ServiceInfo
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.background.GraceService
import com.fernandocorreia.khepri.background.ServiceGraceStarter
import com.fernandocorreia.khepri.core.common.GraceKeeper
import com.fernandocorreia.khepri.core.common.GraceNames
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The service that keeps a coach request alive: foreground first, then gone once nothing holds it. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, sdk = [35])
class GraceServiceTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var keeper: GraceKeeper

    @Before fun inject() = hilt.inject()

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun start() = Robolectric.buildService(GraceService::class.java).create().startCommand(0, 1).get()

    /** Holds a grace until the returned gate opens. */
    private fun hold(): CompletableDeferred<Unit> {
        val gate = CompletableDeferred<Unit>()
        CoroutineScope(Dispatchers.Unconfined).launch { keeper.run("Coach reply") { gate.await() } }
        return gate
    }

    @Test
    fun `with nothing holding a grace it goes foreground, then stops itself`() {
        val service = start()
        assertNotNull("a started foreground service must go foreground", shadowOf(service).lastForegroundNotification)
        idle()
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun `it stays while a request holds a grace and stops when it lets go`() {
        val gate = hold()
        val service = start()
        idle()
        assertFalse(shadowOf(service).isStoppedBySelf)
        gate.complete(Unit)
        idle()
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun `its timeout ends the grace and stops it`() {
        val gate = hold()
        val service = start()
        idle()
        service.onTimeout(1, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
        assertFalse(keeper.heldSince(Instant.now()))
        assertTrue(shadowOf(service).isStoppedBySelf)
        gate.complete(Unit)
    }

    @Test
    @Suppress("DEPRECATION")
    fun `its timeout on API 34, which passes no type, ends the grace too`() {
        val gate = hold()
        val service = start()
        idle()
        service.onTimeout(1)
        assertFalse(keeper.heldSince(Instant.now()))
        assertTrue(shadowOf(service).isStoppedBySelf)
        gate.complete(Unit)
    }

    @Test
    fun `the notification says what is under way`() {
        fun title(name: String): String {
            val intent = GraceService.intent(ApplicationProvider.getApplicationContext(), name)
            val service = Robolectric.buildService(GraceService::class.java, intent).create().startCommand(0, 1).get()
            return shadowOf(shadowOf(service).lastForegroundNotification).contentTitle.toString()
        }
        assertEquals("Your coach is replying", title("Coach reply"))
        assertEquals("Reading your plan\u2026", title(GraceNames.PLAN_READ))
        assertEquals("Saving\u2026", title(GraceNames.PLAN_SAVE))
    }

    @Test
    @Config(sdk = [33])
    fun `below API 34 there is no grace to start`() {
        assertFalse(ServiceGraceStarter(ApplicationProvider.getApplicationContext()).start("Coach reply"))
    }
}
