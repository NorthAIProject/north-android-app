package com.fernandocorreia.khepri

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.feature.share.ui.ShareViewModel
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The real activity and graph. The session is never started here, so it stays unread. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class ShareActivityTest {
    private val hilt = HiltAndroidRule(this)
    private val compose = createEmptyComposeRule()

    @get:Rule val rules: RuleChain = RuleChain.outerRule(hilt).around(compose)

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val share = Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(context.packageName)

    private fun opened(intent: Intent, check: (ShareViewModel) -> Unit) {
        val named = Intent(intent).setClass(context, ShareActivity::class.java)
        ActivityScenario.launch<ShareActivity>(named).use { scenario ->
            scenario.onActivity { check(ViewModelProvider(it)[ShareViewModel::class.java]) }
        }
    }

    @Test
    fun `a text shared from another app opens this window, and a file does not`() {
        val packages = context.packageManager
        assertEquals(ComponentName(context, ShareActivity::class.java), share.resolveActivity(packages))
        assertNull(Intent(share).setType("image/png").resolveActivity(packages))
    }

    @Test
    fun `it takes the text and its subject`() {
        val page = share.putExtra(Intent.EXTRA_TEXT, "https://example.com/a").putExtra(Intent.EXTRA_SUBJECT, "Squats")
        opened(page) {
            assertEquals("https://example.com/a", it.state.value.item?.link)
            assertEquals("Squats", it.state.value.title)
            assertEquals(SessionOutlook.Reading, it.state.value.outlook)
        }
    }

    @Test
    fun `without a text there is nothing to keep`() = opened(share) { assertEquals(true, it.state.value.item?.isEmpty) }

    @Test
    fun `no ViewModel is handed what another app put in`() {
        val named = Intent(share).putExtra("theirs", "anything").setClass(context, ShareActivity::class.java)
        ActivityScenario.launch<ShareActivity>(named).use { scenario ->
            scenario.onActivity { assertEquals(true, it.defaultViewModelCreationExtras[DEFAULT_ARGS_KEY]?.isEmpty) }
        }
    }

    @Test
    fun `it draws its sheet`() {
        val named = Intent(share).setClass(context, ShareActivity::class.java)
        ActivityScenario.launch<ShareActivity>(named).use {
            compose.waitUntil(TIMEOUT_MS) {
                compose.onAllNodes(hasText("Rumosol")).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
