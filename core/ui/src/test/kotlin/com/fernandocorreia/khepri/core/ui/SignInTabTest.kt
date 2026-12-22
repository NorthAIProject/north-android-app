package com.fernandocorreia.khepri.core.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.browser.auth.AuthTabIntent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SignInTabTest {
    @get:Rule val compose = createComposeRule()

    private val launched = mutableListOf<Intent>()
    private val returned = mutableListOf<Uri>()
    private lateinit var open: (String) -> Boolean

    /** Answers every launch with [answer], as the browser would. */
    private fun show(answer: () -> Pair<Int, Intent?>) {
        val browser =
            object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?,
                ) {
                    launched += input as Intent
                    val (code, data) = answer()
                    dispatchResult(requestCode, code, data)
                }
            }
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry = browser
            }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                open = rememberSignInTab { returned += it }
            }
        }
    }

    @Test
    fun `opens the page in an Auth Tab that ends on the app's scheme, and hands back the address`() {
        val back = "khepri://fitness/strava?result=connected"
        show { Activity.RESULT_OK to Intent().setData(back.toUri()) }
        compose.runOnIdle { open(PAGE) }
        compose.waitForIdle()
        val intent = launched.single()
        assertEquals(PAGE, intent.dataString)
        assertTrue(intent.getBooleanExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, false))
        assertEquals("khepri", intent.getStringExtra(AuthTabIntent.EXTRA_REDIRECT_SCHEME))
        assertEquals(listOf(back), returned.map { it.toString() })
    }

    @Test
    fun `a closed tab hands back nothing, and a phone with no browser says it opened nothing`() {
        var browser = true
        show { if (browser) Activity.RESULT_CANCELED to null else throw ActivityNotFoundException() }
        assertTrue(compose.runOnIdle { open(PAGE) })
        browser = false
        assertFalse(compose.runOnIdle { open(PAGE) })
        compose.waitForIdle()
        assertEquals(2, launched.size)
        assertTrue(returned.isEmpty())
    }

    private companion object {
        const val PAGE = "https://www.strava.com/oauth/authorize?state=abc"
    }
}
