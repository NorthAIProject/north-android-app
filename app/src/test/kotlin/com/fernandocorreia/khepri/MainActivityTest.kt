package com.fernandocorreia.khepri

import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.view.WindowCompat
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriColors
import com.fernandocorreia.khepri.di.AppearanceFlags
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting
import com.fernandocorreia.khepri.feature.settings.domain.appearance.StoredAppearance
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The real activity and graph. The session is never started here (HiltTestApplication), so the phase stays Launching.
 * The phone is light and Dark was chosen on it before this launch.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class MainActivityTest {
    private val hilt = HiltAndroidRule(this)
    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule val rules: RuleChain = RuleChain.outerRule(hilt).around(ChoseDark()).around(compose)

    @Test
    fun `the activity composes the phase root once this phone's appearance is read`() {
        compose.waitUntil(TIMEOUT_MS) {
            compose.onAllNodesWithTag("phase-launching").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("phase-launching").assertExists()
    }

    @Test
    fun `the window opens in the appearance chosen on this phone, before any account is read`() {
        compose.waitUntil(TIMEOUT_MS) {
            compose.onAllNodesWithTag("phase-launching").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle {
            val window = compose.activity.window
            assertEquals(KhepriColors.Dark.background.toArgb(), (window.decorView.background as ColorDrawable).color)
            assertFalse(WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars)
        }
    }

    /** Writes the `device` file as an earlier run left it, and lets go of it: DataStore allows one owner per file. */
    private class ChoseDark : ExternalResource() {
        override fun before() =
            runBlocking(Dispatchers.IO) {
                val job = Job()
                val file =
                    ApplicationProvider.getApplicationContext<HiltTestApplication>().preferencesDataStoreFile("device")
                val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
                AppearanceFlags(store).write(StoredAppearance(AppearanceSetting.Dark))
                job.cancelAndJoin()
            }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
