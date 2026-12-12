@file:OptIn(ExperimentalCoroutinesApi::class)

package com.fernandocorreia.khepri.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fernandocorreia.khepri.core.session.AppPhase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearsOnEntryTest {
    class Probe : ViewModel() {
        var cleared = false

        override fun onCleared() {
            cleared = true
        }
    }

    private fun ViewModelStore.probe(): Probe =
        ViewModelProvider(this, viewModelFactory { initializer { Probe() } })[Probe::class.java]

    @Test
    fun `a wizard left behind by a rotation is emptied when onboarding begins again, not while it lasts`() =
        runTest(UnconfinedTestDispatcher()) {
            val wizard = ViewModelStore()
            val phase = MutableStateFlow<AppPhase>(AppPhase.Onboarding)
            backgroundScope.launch {
                phase.clearsOnEntry { if (it == AppPhase.Onboarding) wizard else null }.collect()
            }
            val first = wizard.probe()

            phase.value = AppPhase.Onboarding
            assertSame(first, wizard.probe())
            phase.value = AppPhase.SignedOut
            assertFalse(first.cleared)

            phase.value = AppPhase.Onboarding
            assertTrue(first.cleared)
            assertNotSame(first, wizard.probe())
        }
}
