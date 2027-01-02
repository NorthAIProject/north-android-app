package com.fernandocorreia.khepri.feature.progress.domain.lock

import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/** Whether the person switched the lock off on this phone. Anything that cannot be read is not off. */
interface PhotoLockStore {
    val isOff: Flow<Boolean>

    suspend fun setOff(off: Boolean)
}

/** [isOn] is the setting; [isOpen] says whether kept photos may be shown now. */
data class PhotoLockState(val isOn: Boolean = true, val isOpen: Boolean = false)

/**
 * The lock on the photos kept with progress checks. It is on unless it was switched off, so it holds from the first
 * photo kept, and for the ones kept on the web. Opened, it stays open until the app leaves the screen. Whoever reads
 * those photos asks [allows] first: locked, none is fetched at all.
 */
@Singleton
class PhotoLock @Inject constructor(private val store: PhotoLockStore) : SignOutCleaner {
    private val opened = MutableStateFlow(false)

    val state: Flow<PhotoLockState> =
        combine(store.isOff, opened) { off, opened -> PhotoLockState(isOn = !off, isOpen = off || opened) }
            .distinctUntilChanged()

    suspend fun allows(): Boolean = opened.value || store.isOff.first()

    /** The person proved who they are, or the phone has nothing to prove it with. */
    fun open() {
        opened.value = true
    }

    fun close() {
        opened.value = false
    }

    /** Off, photos show at once. On, they are locked at once, unless they were opened since the app came forward. */
    suspend fun switch(on: Boolean) {
        store.setOff(!on)
    }

    /** The next account starts with a lock, and a closed one. */
    override suspend fun afterLogout(reason: SignOutReason) {
        close()
        store.setOff(false)
    }
}
