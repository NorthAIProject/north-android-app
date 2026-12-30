package com.fernandocorreia.khepri.spike.health.reader

import android.app.ActivityManager
import android.content.Context
import android.os.Process
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** Reads from the background. The process's importance beside each result says whether it really was. */
class ReadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val state = ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState)
        // 100 is in front, 125 a foreground service, 200 visible; anything above is the background.
        Log.i(TAG, "worker: pid ${Process.myPid()}, importance ${state.importance}")
        val checks = Checks(applicationContext)
        checks.run("read")
        checks.run("changes")
        return Result.success()
    }
}
