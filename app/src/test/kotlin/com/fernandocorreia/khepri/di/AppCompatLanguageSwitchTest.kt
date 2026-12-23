package com.fernandocorreia.khepri.di

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.LocaleManagerCompat
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.MainActivity
import com.fernandocorreia.khepri.R
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.debug.StrictModeInitializer
import com.fernandocorreia.khepri.feature.settings.domain.language.AccountLanguage
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/** The test already runs on the main thread, so work queued on it would wait for the test to end. */
internal object OnThisThread : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Unconfined
    override val io: CoroutineDispatcher = Dispatchers.Unconfined
    override val default: CoroutineDispatcher = Dispatchers.Unconfined
}

/** AppCompat reads and writes the language as the activity attaches, so the policy is there first. */
private object StrictModeOn : ExternalResource() {
    override fun before() = StrictModeInitializer.install()
}

/**
 * The real activity under the debug build's StrictMode, on the oldest Android and on the newest AppCompat stores for.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, sdk = [Build.VERSION_CODES.P, Build.VERSION_CODES.S_V2])
class AppCompatLanguageSwitchTest {
    private val hilt = HiltAndroidRule(this)
    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule val rules: RuleChain = RuleChain.outerRule(hilt).around(StrictModeOn).around(compose)

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val switch = AppCompatLanguageSwitch(context, OnThisThread)

    /** One after the other, with nothing of the activity's in between. */
    private fun show(vararg languages: AccountLanguage) {
        compose.runOnUiThread { runBlocking { languages.forEach { switch.show(it) } } }
        compose.waitForIdle()
    }

    private fun shown(): String {
        var text = ""
        compose.activityRule.scenario.onActivity { text = it.getString(R.string.shown_language) }
        return text
    }

    @After
    fun reset() = compose.runOnUiThread {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
    }

    @Test
    fun `the activity follows the account's language, and the phone's own needs no setting`() {
        assertEquals("en", shown())
        listOf(AccountLanguage.Spanish, AccountLanguage.PortugueseBrazil, AccountLanguage.PortuguesePortugal).forEach {
            show(it)
            assertEquals(it.tag, shown())
        }
        // What it shows then is for a device: under Robolectric AppCompat has the activity share the app's resources.
        show(AccountLanguage.English)
        assertEquals("", AppCompatDelegate.getApplicationLocales().toLanguageTags())
    }

    @Test
    fun `a language set before the last one is stored still counts`() {
        show(AccountLanguage.Spanish)
        show(AccountLanguage.English, AccountLanguage.Spanish)
        assertEquals("es", shown())
        assertEquals("es", AppCompatDelegate.getApplicationLocales().toLanguageTags())
    }

    @Test
    fun `the language is on disk for the next launch`() {
        show(AccountLanguage.Spanish)
        assertEquals(
            "es",
            runBlocking(Dispatchers.IO) { LocaleManagerCompat.getApplicationLocales(context) }.toLanguageTags(),
        )
    }

    @Test
    @Config(qualifiers = "es-rMX")
    fun `a phone that speaks the account's language keeps its own region's dates and numbers`() {
        assertEquals("es", shown())
        show(AccountLanguage.Spanish)
        assertEquals("", AppCompatDelegate.getApplicationLocales().toLanguageTags())
        show(AccountLanguage.English)
        assertEquals("en", AppCompatDelegate.getApplicationLocales().toLanguageTags())
        show(AccountLanguage.Spanish)
        assertEquals("", AppCompatDelegate.getApplicationLocales().toLanguageTags())
    }

    @Test
    fun `a language already shown changes nothing, so the activity is not recreated`() {
        var before: MainActivity? = null
        compose.activityRule.scenario.onActivity { before = it }
        show(AccountLanguage.English)
        compose.activityRule.scenario.onActivity { assertSame(before, it) }
    }

    @Test
    fun `every account language has a translation, and Android offers the same four in its own settings`() {
        val translated =
            AccountLanguage.entries.map {
                val configuration = Configuration().apply { setLocales(LocaleList.forLanguageTags(it.tag)) }
                context.createConfigurationContext(configuration).getString(R.string.shown_language)
            }
        assertEquals(AccountLanguage.entries.map { it.tag }, translated)
        val offered = buildList {
            val xml = context.resources.getXml(R.xml.locales_config)
            while (xml.next() != XmlPullParser.END_DOCUMENT) {
                if (xml.eventType == XmlPullParser.START_TAG && xml.name == "locale") {
                    add(xml.getAttributeValue("http://schemas.android.com/apk/res/android", "name"))
                }
            }
        }
        assertEquals(AccountLanguage.entries.map { it.tag }, offered)
    }
}
