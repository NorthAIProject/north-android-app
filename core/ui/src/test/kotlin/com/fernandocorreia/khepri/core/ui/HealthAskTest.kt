package com.fernandocorreia.khepri.core.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HealthAskTest {
    @get:Rule val compose = createComposeRule()

    private val asked = mutableListOf<Set<*>>()
    private var answers = 0

    private fun ask(present: Boolean) {
        val system =
            object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?,
                ) {
                    if (!present) throw ActivityNotFoundException()
                    asked += input as Set<*>
                    dispatchResult(requestCode, Activity.RESULT_CANCELED, null)
                }
            }
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry = system
            }
        lateinit var open: (Set<String>) -> Unit
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                open = rememberHealthAsk { answers++ }
            }
        }
        compose.runOnIdle { open(setOf("steps")) }
        compose.waitForIdle()
    }

    @Test
    fun `asks for what it was given, and a refusal is an answer`() {
        ask(present = true)
        assertEquals(listOf(setOf("steps")), asked)
        assertEquals(1, answers)
    }

    @Test
    fun `with nothing on the phone to ask, the answer comes at once`() {
        ask(present = false)
        assertEquals(1, answers)
    }

    @Test
    fun `installing opens the Play Store, or the web without it`() {
        val opened = mutableListOf<Intent>()
        var store = true
        val phone =
            object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
                override fun startActivity(intent: Intent) {
                    if (!store && intent.`package` != null) throw ActivityNotFoundException()
                    opened += intent
                }
            }
        lateinit var install: () -> Unit
        compose.setContent {
            CompositionLocalProvider(LocalContext provides phone) { install = rememberHealthInstall() }
        }
        compose.runOnIdle { install() }
        store = false
        compose.runOnIdle { install() }
        assertEquals(
            listOf(
                "market://details?id=com.google.android.apps.healthdata",
                "https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata",
            ),
            opened.map { it.dataString },
        )
    }
}
