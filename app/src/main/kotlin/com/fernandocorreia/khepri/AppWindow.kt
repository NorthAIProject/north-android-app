package com.fernandocorreia.khepri

import android.graphics.Color
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.toArgb
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.designsystem.theme.isDark
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting

internal fun AppearanceSetting.toTheme(): Appearance =
    when (this) {
        AppearanceSetting.System -> Appearance.System
        AppearanceSetting.Light -> Appearance.Light
        AppearanceSetting.Dark -> Appearance.Dark
    }

/**
 * Keeps the launch screen up until [ready]: the stored appearance is read off the main thread, and a first frame drawn
 * without it would flash the phone's own.
 */
internal fun ComponentActivity.holdFirstFrameUntil(ready: () -> Boolean) {
    val content = findViewById<View>(android.R.id.content)
    content.viewTreeObserver.addOnPreDrawListener(
        object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!ready()) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        }
    )
}

/** What the theme does not draw follows it too: the status and navigation bar icons, and the window behind the app. */
@Composable
internal fun ComponentActivity.WindowFollows(appearance: Appearance) {
    val dark = appearance.isDark()
    val background = KhepriTheme.colors.background.toArgb()
    DisposableEffect(dark, background) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
            navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
        )
        window.decorView.setBackgroundColor(background)
        onDispose {}
    }
}

/** `enableEdgeToEdge`'s own scrims behind three-button navigation, which it does not expose. */
private val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
