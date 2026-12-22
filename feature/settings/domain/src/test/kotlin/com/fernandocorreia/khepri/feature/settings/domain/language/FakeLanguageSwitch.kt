package com.fernandocorreia.khepri.feature.settings.domain.language

/** Records each language the app was put in. */
class FakeLanguageSwitch : LanguageSwitch {
    val shown = mutableListOf<AccountLanguage>()

    override suspend fun show(language: AccountLanguage) {
        shown += language
    }
}
