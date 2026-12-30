package com.fernandocorreia.khepri.demo

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle

/** Whether this process was launched with `demo-health`. */
internal object DemoHealth {
    @Volatile var isOn = false
}

/**
 * Holds nothing: a provider is what Android starts before the first screen, so this sees that screen's launch extras
 * without the app's own code knowing of it.
 */
internal class DemoHealthProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        (context?.applicationContext as? Application)?.registerActivityLifecycleCallbacks(ReadsLaunch)
        return true
    }

    override fun query(
        uri: Uri,
        columns: Array<String>?,
        where: String?,
        with: Array<String>?,
        order: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, where: String?, with: Array<String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, where: String?, with: Array<String>?): Int = 0
}

internal object ReadsLaunch : Application.ActivityLifecycleCallbacks {
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        if (activity.intent?.getBooleanExtra("demo-health", false) == true) DemoHealth.isOn = true
    }

    override fun onActivityStarted(activity: Activity) = Unit

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
