package com.fernandocorreia.khepri.feature.settings.domain

import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceChoice
import com.fernandocorreia.khepri.feature.settings.domain.language.LanguageChoice
import com.fernandocorreia.khepri.feature.settings.domain.repository.AccountSettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Each time someone is signed in, launch included, the app takes the account's language and appearance, which may have
 * changed on the web or another phone (iOS `syncFromAccount`). Best effort: offline keeps what this phone has.
 */
@Singleton
class AccountSettingsSync
@Inject
constructor(
    private val repository: AccountSettingsRepository,
    private val appearance: AppearanceChoice,
    private val language: LanguageChoice,
    signedIn: SignedInState,
    @AccountScope private val account: CoroutineScope,
    @ApplicationScope scope: CoroutineScope,
) {
    init {
        scope.launch { signedIn.account.collect { id -> if (id != null) account.launch { sync(id) } } }
    }

    private suspend fun sync(id: String) {
        val appearanceMark = appearance.mark()
        val languageMark = language.mark()
        val settings = (repository.accountSettings() as? Outcome.Ok)?.value ?: return
        language.adopt(settings.locale, languageMark)
        appearance.adopt(id, settings.appearance, appearanceMark)
    }
}
