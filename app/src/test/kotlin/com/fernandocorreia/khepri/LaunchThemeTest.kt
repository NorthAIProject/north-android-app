package com.fernandocorreia.khepri

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.ContextThemeWrapper
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriColors
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The launch screen is the first screen's background, as on iOS, so the app does not flash as it opens. */
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class LaunchThemeTest {
    private fun launchBackground(): Int {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val theme =
            context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0).themeResource
        val attributes =
            ContextThemeWrapper(context, theme).obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground))
        return (attributes.getDrawable(0) as ColorDrawable).color.also { attributes.recycle() }
    }

    private fun sign() = ApplicationProvider.getApplicationContext<Context>().getColor(R.color.shortcut_sign)

    @Test
    @Config(qualifiers = "notnight")
    fun `the shortcuts are signed in the app's colour, light`() =
        assertEquals(KhepriColors.Light.signal.toArgb(), sign())

    @Test
    @Config(qualifiers = "night")
    fun `the shortcuts are signed in the app's colour, dark`() = assertEquals(KhepriColors.Dark.signal.toArgb(), sign())

    @Test
    @Config(qualifiers = "notnight")
    fun `light on a light phone`() = assertEquals(KhepriColors.Light.background.toArgb(), launchBackground())

    @Test
    @Config(qualifiers = "night")
    fun `dark on a dark phone`() = assertEquals(KhepriColors.Dark.background.toArgb(), launchBackground())
}
