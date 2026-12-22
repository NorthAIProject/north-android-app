package com.fernandocorreia.khepri.feature.settings.ui.connections

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ScreenRequest
import com.fernandocorreia.khepri.core.navigation.ui.LocalScreenAsks
import com.fernandocorreia.khepri.core.navigation.ui.ScreenAsks
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaStatus
import com.fernandocorreia.khepri.feature.settings.domain.usecase.BeginStravaConnect
import com.fernandocorreia.khepri.feature.settings.domain.usecase.DisconnectStrava
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadStrava
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SyncStrava
import java.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Strava's page with its ViewModel: Connect reaches the browser, and both ways back reach the page. */
@RunWith(AndroidJUnit4::class)
class StravaPageTest {
    @get:Rule val compose = createComposeRule()

    private val repository =
        FakeStrava().apply { status = StravaStatus(configured = true, connected = false, syncPending = false) }
    private val launched = mutableListOf<Intent>()
    private var answer: Pair<Int, Intent?> = Activity.RESULT_CANCELED to null
    private val browser =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) {
                        launched += input as Intent
                        dispatchResult(requestCode, answer.first, answer.second)
                    }
                }
        }
    private val asks =
        object : ScreenAsks {
            override val requests = MutableStateFlow<List<ScreenRequest>>(emptyList())

            override fun consume(request: ScreenRequest) {
                requests.value -= request
            }
        }

    private fun show() {
        val writes = immediateAccountWrites()
        val model =
            StravaViewModel(
                LoadStrava(repository),
                BeginStravaConnect(repository, writes),
                SyncStrava(repository, writes),
                DisconnectStrava(repository, writes),
                Clock.systemUTC(),
                SavedStateHandle(),
            )
        compose.setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides browser,
                LocalScreenAsks provides asks,
            ) {
                KhepriTheme { StravaPage(onBack = {}, viewModel = model) }
            }
        }
    }

    private fun connectAnswering(address: String) {
        answer = Activity.RESULT_OK to Intent().setData(address.toUri())
        compose.onNodeWithTag("strava-connect").performClick()
        compose.waitForIdle()
    }

    @Test
    fun `Connect opens the sign-in, and the address it ends on says what happened`() {
        show()
        connectAnswering("khepri://fitness/strava?result=expired")
        assertEquals(STRAVA_SIGN_IN, launched.single().dataString)
        compose.onNodeWithText("That took too long. Try connecting again.").assertIsDisplayed()
        compose.onNodeWithTag("strava-connect").assertIsEnabled()
    }

    @Test
    fun `an address that is not Strava's says nothing`() {
        show()
        connectAnswering("khepri:nonsense")
        compose.onNodeWithTag("settings-error").assertDoesNotExist()
    }

    @Test
    fun `the link a browser hands to the app says the same, once`() {
        show()
        asks.requests.value = listOf(ScreenRequest(0, ScreenAsk.StravaReturned("cancelled")))
        compose.waitForIdle()
        compose.onNodeWithText("Strava was not connected.").assertIsDisplayed()
        assertTrue(asks.requests.value.isEmpty())
    }
}
