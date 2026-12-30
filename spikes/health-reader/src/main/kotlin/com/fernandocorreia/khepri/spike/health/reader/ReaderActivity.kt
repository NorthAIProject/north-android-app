package com.fernandocorreia.khepri.spike.health.reader

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.health.connect.client.PermissionController
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Runs one check and logs it under S4.
 *
 *     adb shell am start -n .../.ReaderActivity --es run status|read|days|workout|token|changes|badtoken|write|ask|schedule
 */
class ReaderActivity : ComponentActivity() {
    private val scope = CoroutineScope(Dispatchers.Main)
    private val ask = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        Log.i(TAG, "ask: granted ${it.size}")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        run(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        run(intent)
    }

    private fun run(intent: Intent) {
        when (val what = intent.getStringExtra("run") ?: return) {
            "ask" -> ask.launch(Checks.permissions)
            "schedule" -> {
                val work = PeriodicWorkRequest.Builder(ReadWorker::class.java, 15, TimeUnit.MINUTES)
                    // Long enough to leave the app and end its process first.
                    .setInitialDelay(20, TimeUnit.SECONDS).build()
                WorkManager.getInstance(this).enqueueUniquePeriodicWork("s4", ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, work)
                Log.i(TAG, "schedule: done")
            }
            else -> scope.launch { Checks(this@ReaderActivity).run(what) }
        }
    }
}
