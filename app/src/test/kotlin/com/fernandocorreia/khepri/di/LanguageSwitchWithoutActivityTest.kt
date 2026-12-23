package com.fernandocorreia.khepri.di

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.feature.settings.domain.language.AccountLanguage
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** From API 33 Android keeps the language, and AppCompat reaches it only through an activity. */
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, sdk = [Build.VERSION_CODES.TIRAMISU])
class LanguageSwitchWithoutActivityTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val switch = AppCompatLanguageSwitch(context, OnThisThread)

    private fun stored() = context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()

    @Test
    fun `the account's language is set and cleared with no activity alive`() = runBlocking {
        switch.show(AccountLanguage.Spanish)
        assertEquals("es", stored())
        switch.show(AccountLanguage.English)
        assertEquals("", stored())
    }
}
