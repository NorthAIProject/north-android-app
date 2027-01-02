package com.fernandocorreia.khepri

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.lifecycle.lifecycleScope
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
import com.fernandocorreia.khepri.shortcuts.LauncherShortcuts
import com.fernandocorreia.khepri.shortcuts.ShortcutIntent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : LocalizedActivity() {
    @Inject lateinit var navigator: Navigator

    @Inject lateinit var installers: Set<@JvmSuppressWildcards EntryInstaller>

    @Inject lateinit var appearance: AppearanceChoice

    @Inject lateinit var reminders: ReminderNotification

    @Inject lateinit var shortcuts: LauncherShortcuts

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A recreated activity gets its original intent again; the link was handled the first time.
        if (savedInstanceState == null) consume(intent)
        lifecycleScope.launch { shortcuts.offerIn(this@MainActivity) }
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
        ShortcutIntent.destination(intent)?.let {
            navigator.open(it)
            setIntent(LinkIntent.consumed(intent))
            return
        }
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
