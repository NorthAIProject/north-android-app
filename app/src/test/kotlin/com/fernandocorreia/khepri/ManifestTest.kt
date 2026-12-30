package com.fernandocorreia.khepri

import android.Manifest
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The merged manifest. Without INTERNET every call fails as "check your connection" and nothing reaches the server. */
@RunWith(AndroidJUnit4::class)
class ManifestTest {
    @Test
    fun `the app may open sockets`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertTrue(Manifest.permission.INTERNET in info.requestedPermissions.orEmpty())
    }

    /** A coach request outlives a look away only through this service; another app must never start it. */
    @Test
    fun `the grace service is a private short service`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertTrue(Manifest.permission.FOREGROUND_SERVICE in info.requestedPermissions.orEmpty())
        val service =
            context.packageManager.getServiceInfo(
                android.content.ComponentName(context, com.fernandocorreia.khepri.background.GraceService::class.java),
                0,
            )
        assertFalse(service.exported)
        assertEquals(
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE,
            service.foregroundServiceType,
        )
    }

    /** Started by its own initializer it would not know Hilt's workers, and would open its database at every launch. */
    @Test
    fun `WorkManager waits to be asked`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val provider =
            context.packageManager.getProviderInfo(
                android.content.ComponentName(context, "androidx.startup.InitializationProvider"),
                PackageManager.GET_META_DATA,
            )
        assertFalse("androidx.work.WorkManagerInitializer" in provider.metaData.keySet())
    }
}
