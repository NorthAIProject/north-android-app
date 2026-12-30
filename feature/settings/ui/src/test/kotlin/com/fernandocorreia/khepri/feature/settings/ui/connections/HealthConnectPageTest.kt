package com.fernandocorreia.khepri.feature.settings.ui.connections

import android.app.Activity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.HEALTH_UNREADABLE
import com.fernandocorreia.khepri.core.common.HealthAccess
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthLink
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class HealthConnectPageTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val now = Instant.parse("2026-12-20T10:00:00Z")
    private var state by mutableStateOf(previewHealth)
    private val events = mutableListOf<Any>()

    private fun show() = shots.show {
        HealthConnectContent(
            state,
            { events += it },
            onChoose = { events += "choose" },
            onInstall = { events += "install" },
            onBack = {},
        )
    }

    private fun page(change: HealthPageState.() -> HealthPageState) {
        state = previewHealth.copy(page = previewHealth.page.change())
    }

    @Test
    fun `on, in every look`() {
        show()
        shots.capture("health_connect")
        compose.onNodeWithTag("health-connect-switch").assertIsOn()
        compose.onNodeWithTag("health-connect-last-sync").assert(hasText("1 hour ago"))
        compose.onNodeWithTag("health-connect-nothing-allowed").assertDoesNotExist()
        compose.onNodeWithTag("health-connect-allow-new").assertDoesNotExist()
        compose.onNodeWithTag("health-connect-background").assert(hasText("On"))
        shots.appearance = Appearance.Dark
        shots.capture("health_connect_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("health_connect_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("health_connect_pt_pt")
    }

    @Test
    fun `off, syncing, new data, nothing allowed and a failure`() {
        state = previewHealth.copy(link = HealthLink())
        show()
        shots.capture("health_connect_off")
        compose.onNodeWithTag("health-connect-switch").assertIsOff()
        compose.onNodeWithTag("health-connect-sync").assertDoesNotExist()
        page { copy(working = true, syncing = true) }
        compose.onNodeWithTag("health-connect-last-sync").assert(hasText("Syncing…"))
        compose.onNodeWithTag("health-connect-sync").assertIsNotEnabled()
        compose.onNodeWithTag("health-connect-switch").assertIsNotEnabled()
        page { copy(access = HealthAccess(anythingAllowed = true, hasNewKinds = true)) }
        compose.onNodeWithTag("health-connect-background").assertDoesNotExist()
        page { copy(access = HealthAccess(anythingAllowed = true, hasNewKinds = true, inBackground = false)) }
        compose.onNodeWithTag("health-connect-background").assert(hasText("Off"))
        shots.capture("health_connect_new_data")
        compose.onNodeWithTag("health-connect-allow-new").assertIsDisplayed()
        page { copy(access = HealthAccess(anythingAllowed = false, hasNewKinds = true)) }
        shots.capture("health_connect_nothing_allowed")
        compose.onNodeWithTag("health-connect-nothing-allowed").assertIsDisplayed()
        compose.onNodeWithTag("health-connect-allow-new").assertDoesNotExist()
        page { copy(error = AppError.Refused(HEALTH_UNREADABLE, null)) }
        shots.capture("health_connect_failed")
        compose.onNodeWithText("Health Connect did not answer. Try again in a moment.").assertIsDisplayed()
    }

    @Test
    fun `a phone that needs it installed, one that cannot have it, and before either is known`() {
        page { copy(availability = null) }
        show()
        compose.onNodeWithTag("health-connect-page-loading").assertIsDisplayed()
        shots.capture("health_connect_loading")
        page { copy(availability = HealthAvailability.NeedsInstall) }
        shots.capture("health_connect_install")
        compose.onNodeWithTag("health-connect-install").performClick()
        assertEquals(listOf<Any>("install"), events)
        page { copy(availability = HealthAvailability.Unavailable) }
        shots.capture("health_connect_unavailable")
        compose.onNodeWithTag("health-connect-switch").assertDoesNotExist()
    }

    @Test
    fun `the rows send their events, and stopping has three answers`() {
        page { copy(access = HealthAccess(anythingAllowed = true, hasNewKinds = true)) }
        show()
        listOf("switch", "sync", "allow-new", "choose").forEach {
            compose.onNodeWithTag("health-connect-$it").performClick()
        }
        page { copy(confirming = true) }
        shots.captureScreen("health_connect_stop")
        listOf("stop", "stop-delete", "stop-cancel").forEach {
            compose.onNodeWithTag("health-connect-$it").performClick()
        }
        assertEquals(
            listOf(
                HealthConnectEvent.AskStop,
                HealthConnectEvent.Sync,
                HealthConnectEvent.AllowNew,
                "choose",
                HealthConnectEvent.Stop,
                HealthConnectEvent.StopAndDelete,
                HealthConnectEvent.CancelStop,
            ),
            events,
        )
    }

    @Test
    fun `the switch opens the system's screen with what the app wants, and its end switches it on`() {
        val asked = mutableListOf<Any?>()
        val system =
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
                            dispatchResult(requestCode, Activity.RESULT_OK, null)
                        }
                    }
            }
        val model =
            HealthConnectViewModel(FakeHealthConnection(now), Clock.fixed(now, ZoneOffset.UTC), SavedStateHandle())
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides system) {
                KhepriTheme { HealthConnectPage(onBack = {}, viewModel = model) }
            }
        }
        compose.onNodeWithTag("health-connect-switch").assertIsOff().performClick()
        compose.waitForIdle()
        assertEquals(listOf<Any?>(setOf("steps", "sleep")), asked)
        compose.onNodeWithTag("health-connect-switch").assertIsOn()
        compose.onNodeWithTag("health-connect-last-sync").assert(hasText("now"))
    }
}
