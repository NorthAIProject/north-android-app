package com.fernandocorreia.khepri.feature.settings.domain.language

/**
 * The languages an account can have (iOS `AppLanguage.all`), each named in itself. The two Portugueses stay apart, as
 * on the web. [tag] is what the profile stores.
 */
enum class AccountLanguage(val tag: String, val ownName: String) {
    English("en", "English"),
    PortuguesePortugal("pt-PT", "Português (Portugal)"),
    PortugueseBrazil("pt-BR", "Português (Brasil)"),
    Spanish("es", "Español");

    companion object {
        /** Null for a language the app has no translation for. */
        fun of(tag: String): AccountLanguage? = entries.firstOrNull { it.tag == tag }
    }
}
