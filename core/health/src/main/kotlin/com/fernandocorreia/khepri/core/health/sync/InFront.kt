package com.fernandocorreia.khepri.core.health.sync

import android.app.ActivityManager
import javax.inject.Inject

/**
 * Whether the person has the app in front of them now. Without leave to read in the background Health Connect answers
 * only then, and an early Android 14 answers a read from the background with nothing instead of refusing it. Asked of
 * the system: the app's own lifecycle says so 700 ms late.
 */
internal fun interface InFront {
    fun now(): Boolean
}

internal class ProcessInFront @Inject constructor() : InFront {
    override fun now(): Boolean {
        val process = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(process)
        return process.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }
}
