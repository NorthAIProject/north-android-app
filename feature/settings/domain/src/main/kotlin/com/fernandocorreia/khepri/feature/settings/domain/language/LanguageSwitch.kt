package com.fernandocorreia.khepri.feature.settings.domain.language

/** Puts the app's own screens in a language, at once, and keeps it for the next launch. */
interface LanguageSwitch {
    suspend fun show(language: AccountLanguage)
}
