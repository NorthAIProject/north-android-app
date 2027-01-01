package com.fernandocorreia.khepri.core.ui

import android.Manifest
import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class NotificationAskTest {
    @get:Rule val compose = createComposeRule()

    private var answers = 0
    private val asked = mutableListOf<Any?>()

    /** Stands in for the system dialog: records the request and answers it with [granted]. */
    private fun registry(granted: Boolean) =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) {
                        asked += input
                        dispatchResult(requestCode, granted)
                    }
                }
        }

    private fun tapContinue(granted: Boolean) {
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry(granted)) {
                val ask = rememberNotificationAsk { answers++ }
                Button(onClick = ask, modifier = Modifier.testTag("continue")) { Text("Continue") }
            }
        }
        compose.onNodeWithTag("continue").performClick()
        compose.waitForIdle()
    }

    @Test
    @Config(sdk = [33])
    fun `on API 33 the system asks, and either answer finishes once`() {
        tapContinue(granted = false)
        assertEquals(listOf<Any?>(Manifest.permission.POST_NOTIFICATIONS), asked)
        assertEquals(1, answers)
    }

    @Test
    @Config(sdk = [33])
    fun `an allowed answer finishes once too`() {
        tapContinue(granted = true)
        assertEquals(1, asked.size)
        assertEquals(1, answers)
    }

    @Test
    @Config(sdk = [33])
    fun `already allowed, nothing is asked`() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        tapContinue(granted = false)
        assertEquals(emptyList<Any?>(), asked)
        assertEquals(1, answers)
    }

    @Test
    @Config(sdk = [32])
    fun `below API 33 there is nothing to ask`() {
        tapContinue(granted = false)
        assertEquals(emptyList<Any?>(), asked)
        assertEquals(1, answers)
    }

    private val application
        get() = ApplicationProvider.getApplicationContext<Application>()

    private fun opened(): Intent? = shadowOf(application).nextStartedActivity

    private fun tap(granted: Boolean = false, action: @Composable () -> () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry(granted)) {
                Button(onClick = action(), modifier = Modifier.testTag("allow")) { Text("Allow") }
            }
        }
        compose.onNodeWithTag("allow").performClick()
        compose.waitForIdle()
    }

    private fun explains(yes: Boolean) =
        shadowOf(application.packageManager)
            .setShouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS, yes)

    @Test
    @Config(sdk = [33])
    fun `allowing asks, and a yes is enough`() {
        tap(granted = true) { rememberNotificationAllow() }
        assertEquals(listOf<Any?>(Manifest.permission.POST_NOTIFICATIONS), asked)
        assertNull(opened())
    }

    @Test
    @Config(sdk = [33])
    fun `a phone that no longer asks opens the app's notification settings`() {
        tap { rememberNotificationAllow() }
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, opened()?.action)
    }

    @Test
    @Config(sdk = [33])
    fun `a refusal is left at that`() {
        explains(true)
        tap { rememberNotificationAllow() }
        assertEquals(1, asked.size)
        assertNull(opened())
    }

    @Test
    @Config(sdk = [32])
    fun `with no permission to ask for, the settings open at once`() {
        tap { rememberNotificationAllow() }
        assertEquals(emptyList<Any?>(), asked)
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, opened()?.action)
    }

    @Test
    @Config(sdk = [33])
    fun `exact alarms open the system's page about this app`() {
        tap { rememberExactAlarmSettings() }
        val page = opened()
        assertEquals(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, page?.action)
        assertEquals("package:${application.packageName}", page?.dataString)
    }

    @Test
    @Config(sdk = [30])
    fun `before Android 12 there is no such page`() {
        tap { rememberExactAlarmSettings() }
        assertNull(opened())
    }
}
