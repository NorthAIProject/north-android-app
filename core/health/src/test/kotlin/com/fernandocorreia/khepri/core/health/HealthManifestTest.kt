package com.fernandocorreia.khepri.core.health

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class HealthManifestTest {
    @Test
    fun `the manifest asks for exactly what the app reads, saves and does in the background`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val asked = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val health = asked.requestedPermissions.orEmpty().filter { it.startsWith("android.permission.health.") }
        val used = HealthKind.entries.map { it.permission } + HealthUse.entries.map { it.permission }
        assertEquals(used.toSet(), health.toSet())
    }

    @Test
    fun `the privacy policy opens in the browser and leaves nothing behind`() {
        val screen = Robolectric.buildActivity(HealthPrivacyActivity::class.java).create().get()
        val opened = shadowOf(screen).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, opened.action)
        assertEquals("https://kheprios.com/privacy", opened.dataString)
        assertTrue(screen.isFinishing)
    }
}
