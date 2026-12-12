package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import android.Manifest
import android.app.Application
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.rememberNotificationAsk
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class NotificationsStepTest {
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
}
