package com.fernandocorreia.khepri

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** What Google's health declaration for the app covers: a permission added here needs one there. */
@RunWith(AndroidJUnit4::class)
class HealthManifestTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `the app reads these kinds of health data, in the background too, and writes workouts only`() {
        val asked = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val health =
            asked.requestedPermissions.orEmpty().filter { it.startsWith(PREFIX) }.map { it.removePrefix(PREFIX) }
        assertEquals(
            setOf(
                "READ_STEPS",
                "READ_DISTANCE",
                "READ_FLOORS_CLIMBED",
                "READ_ELEVATION_GAINED",
                "READ_ACTIVE_CALORIES_BURNED",
                "READ_EXERCISE",
                "READ_VO2_MAX",
                "READ_HEART_RATE",
                "READ_RESTING_HEART_RATE",
                "READ_HEART_RATE_VARIABILITY",
                "READ_RESPIRATORY_RATE",
                "READ_OXYGEN_SATURATION",
                "READ_BLOOD_PRESSURE",
                "READ_SLEEP",
                "READ_MINDFULNESS",
                "READ_HYDRATION",
                "READ_NUTRITION",
                "READ_WEIGHT",
                "WRITE_EXERCISE",
                "READ_HEALTH_DATA_IN_BACKGROUND",
            ),
            health.toSet(),
        )
    }

    /** Android 14 and later refuse the permission request of an app without the second one. */
    @Test
    fun `Health Connect finds the privacy policy, before and after Android 14`() {
        val before = Intent("androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE")
        val after =
            Intent(Intent.ACTION_VIEW_PERMISSION_USAGE).addCategory("android.intent.category.HEALTH_PERMISSIONS")
        listOf(before, after).forEach { intent ->
            val found = context.packageManager.queryIntentActivities(intent.setPackage(context.packageName), 0)
            assertEquals(1, found.size)
        }
    }

    private companion object {
        const val PREFIX = "android.permission.health."
    }
}
