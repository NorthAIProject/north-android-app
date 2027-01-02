package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.feature.progress.domain.lock.PhotoLock
import com.fernandocorreia.khepri.feature.progress.domain.lock.PhotoLockState
import com.fernandocorreia.khepri.feature.progress.domain.lock.PhotoLockStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PhotoLockTest {
    private val store =
        object : PhotoLockStore {
            override val isOff = MutableStateFlow(false)

            override suspend fun setOff(off: Boolean) {
                isOff.value = off
            }
        }
    private val lock = PhotoLock(store)

    @Test
    fun `it is on before anyone asked for it, and holds until it is opened`() = runTest {
        assertEquals(PhotoLockState(isOn = true, isOpen = false), lock.state.first())
        assertFalse(lock.allows())
        lock.open()
        assertEquals(PhotoLockState(isOn = true, isOpen = true), lock.state.first())
        assertTrue(lock.allows())
        lock.close()
        assertFalse(lock.allows())
    }

    @Test
    fun `switched off it stays open, and switched on again it holds from the next time`() = runTest {
        lock.open()
        lock.switch(on = false)
        lock.close()
        assertEquals(PhotoLockState(isOn = false, isOpen = true), lock.state.first())
        lock.open()
        lock.switch(on = true)
        assertTrue(lock.allows())
        lock.close()
        assertFalse(lock.allows())
    }

    @Test
    fun `the next account finds it on and closed`() = runTest {
        lock.open()
        lock.switch(on = false)
        lock.afterLogout(SignOutReason.entries.first())
        assertEquals(PhotoLockState(isOn = true, isOpen = false), lock.state.first())
    }
}
