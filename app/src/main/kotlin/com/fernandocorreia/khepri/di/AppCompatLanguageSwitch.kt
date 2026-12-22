package com.fernandocorreia.khepri.di

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.LocaleManagerCompat
import androidx.core.os.LocaleListCompat
import com.fernandocorreia.khepri.R
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.feature.settings.domain.language.AccountLanguage
import com.fernandocorreia.khepri.feature.settings.domain.language.LanguageSwitch
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.withContext

/**
 * The app's own language, kept by Android from API 33 and by AppCompat below it. Changing it recreates the activity, so
 * nothing is set when the app already shows the language. On a phone that speaks it by itself the app's own is cleared,
 * not set: an English (UK) phone keeps its dates and numbers.
 */
class AppCompatLanguageSwitch
@Inject
constructor(@ApplicationContext private val context: Context, private val dispatchers: DispatcherProvider) :
    LanguageSwitch {
    override suspend fun show(language: AccountLanguage) =
        withContext(dispatchers.main) {
            val own = AppCompatDelegate.getApplicationLocales()
            val phone = LocaleManagerCompat.getSystemLocales(context)
            when (language.tag) {
                shownFor(if (own.isEmpty) phone else own) -> Unit
                shownFor(phone) -> AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
                else -> AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
            }
        }

    /** The translation Android picks for [locales], asked of the resources themselves. */
    private fun shownFor(locales: LocaleListCompat): String {
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocales(LocaleList.forLanguageTags(locales.toLanguageTags()))
        return context.createConfigurationContext(configuration).getString(R.string.shown_language)
    }
}
