package com.fernandocorreia.khepri.di

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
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
import javax.inject.Singleton
import kotlinx.coroutines.withContext

/**
 * The app's own language, kept by Android from API 33 and by AppCompat below it. Changing it recreates the activity, so
 * nothing is set when the app already shows the language. On a phone that speaks it by itself the app's own is cleared,
 * not set: an English (UK) phone keeps its dates and numbers.
 */
@Singleton
class AppCompatLanguageSwitch
@Inject
constructor(@ApplicationContext private val context: Context, private val dispatchers: DispatcherProvider) :
    LanguageSwitch {
    /** What this process last set below API 33: AppCompat stores it a little later. */
    @Suppress("AccountStateNeedsCleaner") // The phone's, as the language itself: it stays at sign-out.
    @Volatile
    private var set: LocaleListCompat? = null

    override suspend fun show(language: AccountLanguage) {
        val own = own()
        val phone = LocaleManagerCompat.getSystemLocales(context)
        when (language.tag) {
            shownFor(if (own.isEmpty) phone else own) -> Unit
            shownFor(phone) -> change("")
            else -> change(language.tag)
        }
    }

    /** The stored one, or below API 33 what was set since: its file is written later. */
    private suspend fun own(): LocaleListCompat =
        set ?: withContext(dispatchers.io) { LocaleManagerCompat.getApplicationLocales(context) }

    /**
     * From API 33 not through AppCompat, which sets nothing while no activity is alive, and not on the main thread:
     * Android writes the language to disk before it answers.
     */
    private suspend fun change(tag: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withContext(dispatchers.io) {
                context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
            }
        } else {
            withContext(dispatchers.main) {
                val locales = LocaleListCompat.forLanguageTags(tag)
                AppCompatDelegate.setApplicationLocales(locales)
                set = locales
            }
        }
    }

    /** The translation Android picks for [locales], asked of the resources themselves. */
    private fun shownFor(locales: LocaleListCompat): String {
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocales(LocaleList.forLanguageTags(locales.toLanguageTags()))
        return context.createConfigurationContext(configuration).getString(R.string.shown_language)
    }
}
