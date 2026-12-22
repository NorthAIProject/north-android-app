package com.fernandocorreia.khepri.feature.settings.domain.language

import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The app follows the account's language (iOS `AppLanguage.apply`): after a save, and each time someone is signed in.
 * One the app has no translation for is ignored.
 */
@Singleton
class LanguageChoice @Inject constructor(private val switch: LanguageSwitch) {
    private val saves = AtomicInteger()

    /** Taken before the account is read, for [adopt]. */
    fun mark(): Int = saves.get()

    /** The account now holds [tag]. */
    suspend fun saved(tag: String) {
        saves.incrementAndGet()
        show(tag)
    }

    /** What the account answered to a read begun at [mark]; a language saved since then is newer and stays. */
    suspend fun adopt(tag: String, mark: Int) {
        if (saves.get() == mark) show(tag)
    }

    private suspend fun show(tag: String) {
        AccountLanguage.of(tag)?.let { switch.show(it) }
    }
}
