package com.fernandocorreia.khepri.background

import android.content.Context
import android.content.Intent
import android.os.Build
import com.fernandocorreia.khepri.core.common.GraceStarter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Starts [GraceService] on API 34+, where short services exist; below that there is no grace and recovery collects. */
internal class ServiceGraceStarter @Inject constructor(@ApplicationContext private val context: Context) :
    GraceStarter {
    override fun start(name: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        return try {
            context.startForegroundService(Intent(context, GraceService::class.java))
            true
        } catch (expected: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException: Android starts one only while the app is in front.
            false
        }
    }
}
