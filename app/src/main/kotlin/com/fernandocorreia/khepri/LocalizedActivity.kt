package com.fernandocorreia.khepri

import android.content.Context
import android.os.Build
import android.os.StrictMode
import androidx.appcompat.app.AppCompatActivity

/** An `AppCompatActivity` because only that one follows the app's own language below API 33. */
abstract class LocalizedActivity : AppCompatActivity() {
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
}
