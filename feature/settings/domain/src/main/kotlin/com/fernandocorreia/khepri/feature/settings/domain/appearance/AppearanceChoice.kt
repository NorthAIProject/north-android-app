package com.fernandocorreia.khepri.feature.settings.domain.appearance

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.repository.AccountSettingsRepository
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * How the app is drawn (iOS `AppModel`'s appearance): this phone's copy, replaced by the account's choice each time
 * someone is signed in, at launch included. A choice draws at once and stays on the phone even when the account cannot
 * be reached; it is then sent the next time the account that made it is signed in, and never to anyone else's.
 */
// AccountStateNeedsCleaner: the phone's own setting, which stays at sign-out; what is unsent names its account.
@Suppress("AccountStateNeedsCleaner")
@Singleton
class AppearanceChoice
@Inject
constructor(
    private val store: AppearanceStore,
    private val repository: AccountSettingsRepository,
    private val signedIn: SignedInState,
    private val writes: AccountWrites,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val current = MutableStateFlow<StoredAppearance?>(null)
    private val choices = AtomicInteger()
    private val writing = Mutex()
    private val sending = Mutex()

    /** Null only until the phone's copy is read at launch. */
    val stored: StateFlow<StoredAppearance?> = current.asStateFlow()

    init {
        scope.launch { current.compareAndSet(null, store.read()) }
    }

    /**
     * Draws the app this way and saves it to the account. Saves run one after another and each sends the choice current
     * when it runs, so Dark then Light in quick succession cannot leave Dark on the account; a failed save that a later
     * choice overtook reports nothing.
     */
    suspend fun choose(setting: AppearanceSetting): Outcome<Unit> {
        val id = signedIn.account.value
        choices.incrementAndGet()
        current.value = StoredAppearance(setting, unsentFor = id)
        persist()
        return if (id == null) Outcome.Ok(Unit) else writes.run { send(id) }
    }

    private suspend fun send(id: String): Outcome<Unit> = sending.withLock {
        val sent = current.value
        if (sent?.unsentFor != id) return@withLock Outcome.Ok(Unit)
        val outcome = repository.saveAppearance(sent.setting)
        if (outcome is Outcome.Ok && current.compareAndSet(sent, sent.copy(unsentFor = null))) persist()
        if (current.value?.setting == sent.setting) outcome else Outcome.Ok(Unit)
    }

    /** Taken before the account is read, for [adopt]. */
    internal fun mark(): Int = choices.get()

    /**
     * What account [id] answered to a read begun at [mark]. An account that never chose keeps this phone's copy, and so
     * does a choice made here since [mark]; one that account did not take yet is sent instead.
     */
    internal suspend fun adopt(id: String, setting: AppearanceSetting?, mark: Int) {
        val here = current.filterNotNull().first()
        if (here.unsentFor == id) {
            send(id)
        } else if (setting != null && choices.get() == mark) {
            if (current.compareAndSet(here, StoredAppearance(setting))) persist()
        }
    }

    /** Whichever write runs last stores the latest choice. */
    private fun persist() {
        scope.launch { writing.withLock { current.value?.let { store.write(it) } } }
    }
}
