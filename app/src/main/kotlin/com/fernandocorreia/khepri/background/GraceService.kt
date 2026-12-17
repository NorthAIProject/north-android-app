package com.fernandocorreia.khepri.background

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.fernandocorreia.khepri.R
import com.fernandocorreia.khepri.core.common.GraceKeeper
import com.fernandocorreia.khepri.core.ui.R as UiR
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * A short foreground service that keeps the process running while a coach request finishes after the person looks away.
 * It goes foreground first on every start (a started service that stops before that crashes the app), then stops itself
 * once nothing holds a grace, or at its own timeout (about 3 minutes). Started only on API 34+.
 */
@AndroidEntryPoint
class GraceService : Service() {
    @Inject lateinit var keeper: GraceKeeper

    private val scope = MainScope()
    private var watching: Job? = null
    private var lastStart = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStart = startId
        if (goForeground()) {
            if (watching == null) {
                watching = scope.launch { keeper.holders.collect { if (it == 0) stopSelfResult(lastStart) } }
            } else if (keeper.holders.value == 0) {
                // Every grace ended while this start was on its way: the watcher's zero was refused for being older.
                stopSelfResult(startId)
            }
        } else {
            keeper.expired()
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    /** Goes foreground at once, as a started foreground service must; false below API 34 or when Android refuses. */
    private fun goForeground(): Boolean {
        // ServiceGraceStarter never starts it below 34.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        return try {
            startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
            true
        } catch (expected: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException: the app left the foreground before the start arrived.
            false
        }
    }

    @Deprecated("Called on API 34; API 35 calls the overload with the service type.")
    override fun onTimeout(startId: Int) {
        expire()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        expire()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun expire() {
        keeper.expired()
        stopSelf()
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(UiR.string.coach_grace_channel),
                NotificationManager.IMPORTANCE_LOW,
            )
        )
        val open =
            packageManager.getLaunchIntentForPackage(packageName)?.let {
                PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
            }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tab_coach)
            .setContentTitle(getString(UiR.string.coach_grace_replying))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    private companion object {
        const val CHANNEL_ID = "coach_replies"
        const val NOTIFICATION_ID = 41
    }
}
