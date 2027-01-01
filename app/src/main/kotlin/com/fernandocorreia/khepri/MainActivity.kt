package com.fernandocorreia.khepri

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.StrictMode
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.NavigationState
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.ui.ProvideReduceMotion
import com.fernandocorreia.khepri.feature.auth.ui.consent.AiConsentScreen
import com.fernandocorreia.khepri.feature.auth.ui.navigation.SignedOutRoot
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.WizardScreen
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceChoice
import com.fernandocorreia.khepri.reminders.ReminderNotification
import com.fernandocorreia.khepri.shell.AppViewModel
import com.fernandocorreia.khepri.shell.MainTabs
import com.fernandocorreia.khepri.shell.ScopedViewModels
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** An `AppCompatActivity` because only that one follows the app's own language below API 33. */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var navigator: Navigator

    @Inject lateinit var installers: Set<@JvmSuppressWildcards EntryInstaller>

    @Inject lateinit var appearance: AppearanceChoice

    @Inject lateinit var reminders: ReminderNotification

    /**
     * Below API 33 AppCompat reads the app's own language here, and stores a new one, both on the main thread: a tag in
     * one small file, needed before anything is drawn. Only that is let past StrictMode.
     */
    override fun attachBaseContext(newBase: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            super.attachBaseContext(newBase)
            return
        }
        val policy = StrictMode.allowThreadDiskWrites()
        try {
            super.attachBaseContext(newBase)
        } finally {
            StrictMode.setThreadPolicy(policy)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A recreated activity gets its original intent again; the link was handled the first time.
        if (savedInstanceState == null) consume(intent)
        var composed = false
        holdFirstFrameUntil { composed }
        setContent {
            val stored by appearance.stored.collectAsStateWithLifecycle()
            stored?.let {
                val theme = it.setting.toTheme()
                KhepriTheme(theme) {
                    WindowFollows(theme)
                    ProvideReduceMotion {
                        // Test tags as resource ids, so UI flows (Maestro) find `login-email` and the like.
                        Box(Modifier.semantics { testTagsAsResourceId = true }) { AppRoot(installers) }
                    }
                }
                SideEffect { composed = true }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consume(intent)
    }

    /** Hands a link to the navigator; an own web link it does not know opens in the browser. Either way, once. */
    private fun consume(intent: Intent) {
        reminders.opened(intent)
        setIntent(LinkIntent.consume(intent, navigator::open, ::openInBrowser))
    }

    private fun openInBrowser(browser: Intent) {
        try {
            startActivity(browser)
        } catch (expected: ActivityNotFoundException) {
            // No browser on the phone: the link is dropped, as iOS drops a link it cannot open.
        }
    }
}

@Composable
internal fun AppRoot(
    installers: Set<EntryInstaller>,
    app: AppViewModel = hiltViewModel(),
    navigation: NavigationState = hiltViewModel(),
) {
    val phase by app.phase.collectAsStateWithLifecycle()
    val asksConsent by app.asksConsent.collectAsStateWithLifecycle()
    val consentSettled by app.consentSettled.collectAsStateWithLifecycle()
    // iOS re-reads the answer whenever the app becomes active; a known answer makes this a no-op.
    LifecycleStartEffect(app) {
        app.onForeground()
        onStopOrDispose {}
    }
    RootContent(
        phase = phase,
        onRetry = app::retry,
        onSignOut = app::signOut,
        signedOut = { ScopedViewModels(app.signedOutStore) { SignedOutRoot() } },
        signedIn = {
            val unread by app.crewUnread.collectAsStateWithLifecycle()
            MainTabs(
                navigation,
                installers,
                app.tour,
                covered = asksConsent || !consentSettled,
                unread = unread.total,
            )
        },
        onboarding = {
            ScopedViewModels(app.onboardingStore) { WizardScreen(onSignOut = app::signOut, covered = asksConsent) }
        },
        asksConsent = asksConsent,
        consent = { ScopedViewModels(app.consentStore) { AiConsentScreen() } },
    )
}
