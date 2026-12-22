package com.fernandocorreia.khepri.feature.settings.domain.language

import kotlinx.coroutines.CompletableDeferred

/** Records each language the app was put in, once [gate], when set, opens. */
class FakeLanguageSwitch : LanguageSwitch {
    var gate: CompletableDeferred<Unit>? = null
    val shown = mutableListOf<AccountLanguage>()

    override suspend fun show(language: AccountLanguage) {
        gate?.await()
        shown += language
    }
}
