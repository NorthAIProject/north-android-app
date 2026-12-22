package com.fernandocorreia.khepri.feature.settings.domain.language

import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The app follows the account's language (iOS `AppLanguage.apply`): after a save, and each time someone is signed in.
 * One the app has no translation for is ignored.
 */
@Singleton
class LanguageChoice @Inject constructor(private val switch: LanguageSwitch) {
    private val saves = AtomicInteger()
    private val lock = Mutex()

    /** Taken before the account is read, for [adopt]. */
    fun mark(): Int = saves.get()

    /** The account now holds [tag]. */
    suspend fun saved(tag: String) {
        saves.incrementAndGet()
        lock.withLock { show(tag) }
    }

    /** What the account answered to a read begun at [mark]; a language saved since then is newer and stays. */
    suspend fun adopt(tag: String, mark: Int) {
        lock.withLock { if (saves.get() == mark) show(tag) }
    }

    private suspend fun show(tag: String) {
        AccountLanguage.of(tag)?.let { switch.show(it) }
    }
}
