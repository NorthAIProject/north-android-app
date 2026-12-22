package com.fernandocorreia.khepri.feature.settings.domain.appearance

import com.fernandocorreia.khepri.core.common.AccountScope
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
    @AccountScope private val account: CoroutineScope,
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
        scope.launch { signedIn.account.collect { id -> if (id != null) account.launch { sync(id) } } }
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

    /**
     * The choice may have changed on the web or another phone. Best effort: offline keeps this phone's copy. An account
     * that never chose keeps it too, and so does a choice made here while the profile was loading.
     */
    private suspend fun sync(id: String) {
        val before = choices.get()
        current.filterNotNull().first()
        val profile = (repository.accountSettings() as? Outcome.Ok)?.value ?: return
        val here = current.value ?: return
        if (here.unsentFor == id) {
            send(id)
        } else if (profile.appearance != null && choices.get() == before) {
            if (current.compareAndSet(here, StoredAppearance(profile.appearance))) persist()
        }
    }

    /** Whichever write runs last stores the latest choice. */
    private fun persist() {
        scope.launch { writing.withLock { current.value?.let { store.write(it) } } }
    }
}
