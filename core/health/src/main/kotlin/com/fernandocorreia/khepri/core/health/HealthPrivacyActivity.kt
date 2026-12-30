package com.fernandocorreia.khepri.core.health

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.core.net.toUri

/** Where Health Connect's own screens send a person who wants the privacy policy: straight on to the browser. */
internal class HealthPrivacyActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            startActivity(Intent(Intent.ACTION_VIEW, PRIVACY_URL.toUri()))
        } catch (expected: ActivityNotFoundException) {
            // No browser on the phone.
        }
        finish()
    }

    private companion object {
        const val PRIVACY_URL = "https://kheprios.com/privacy"
    }
}
