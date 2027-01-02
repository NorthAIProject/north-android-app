package com.fernandocorreia.khepri.shortcuts

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutManager
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.navigation.AppDestination
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherShortcutsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(ShortcutManager::class.java)
    private val account = MutableStateFlow<String?>("one")
    private val dispatchers =
        object : DispatcherProvider {
            override val main: CoroutineDispatcher = Dispatchers.Unconfined
            override val io: CoroutineDispatcher = Dispatchers.Unconfined
            override val default: CoroutineDispatcher = Dispatchers.Unconfined
        }
    private val shortcuts =
        LauncherShortcuts(
            context,
            {
                object : SignedInState {
                    override val account = this@LauncherShortcutsTest.account
                }
            },
            dispatchers,
            CoroutineScope(Dispatchers.Unconfined),
        )

    private fun offered() = manager.dynamicShortcuts.sortedBy { it.rank }

    private fun labels() = offered().map { it.shortLabel.toString() }

    @Test
    fun `who is signed in has the four, in the order of iOS`() = runBlocking {
        shortcuts.offer()
        assertEquals(listOf("Capture", "Check In", "Start Workout", "Log Water"), labels())
        assertEquals(
            listOf(AppDestination.QuickAdd, AppDestination.CheckInFlow, AppDestination.NextWorkout(start = true), null),
            offered().map { ShortcutIntent.destination(checkNotNull(it.intent)) },
        )
        assertEquals(LogWaterActivity::class.java.name, offered().last().intent?.component?.className)
    }

    @Test
    fun `they speak the language of the activity that asks`() {
        val portuguese = Configuration().apply { setLocale(Locale.forLanguageTag("pt-PT")) }
        shortcuts.offerIn(context.createConfigurationContext(portuguese))
        assertEquals("Registar água", labels().last())
    }

    @Test
    fun `the exercise opened last comes after them, alone`() = runBlocking {
        shortcuts.offer()
        shortcuts.opened("push-up", "Push-up")
        shortcuts.opened("goblet-squat", "Goblet squat")
        shortcuts.offer()
        assertEquals(listOf("Capture", "Check In", "Start Workout", "Log Water", "Goblet squat"), labels())
        assertEquals(
            AppDestination.Exercise("goblet-squat"),
            ShortcutIntent.destination(checkNotNull(offered().last().intent)),
        )
    }

    @Test
    fun `signing out takes them all away, and nothing that comes late brings one back`() = runBlocking {
        shortcuts.offer()
        shortcuts.opened("push-up", "Push-up")
        account.value = null
        shortcuts.afterLogout(SignOutReason.Explicit)
        shortcuts.offer()
        shortcuts.opened("push-up", "Push-up")
        assertEquals(emptyList<String>(), labels())
    }

    @Test
    fun `only a shortcut's own intent leads somewhere, and not when Android replays it`() {
        val capture = ShortcutIntent.to(context, ShortcutIntent.Place.Capture)
        assertEquals(AppDestination.QuickAdd, ShortcutIntent.destination(capture))
        assertNull(ShortcutIntent.destination(Intent(capture).setAction(Intent.ACTION_MAIN)))
        assertNull(ShortcutIntent.destination(Intent(capture).putExtra("place", "Elsewhere")))
        assertNull(ShortcutIntent.destination(Intent(capture).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)))
    }

    @Test
    fun `no other app can log water`() {
        val water = checkNotNull(LogWaterActivity.intent(context).component)
        assertFalse(context.packageManager.getActivityInfo(water, 0).exported)
    }
}
