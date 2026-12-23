package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.TakePlanPhoto

/** Where the camera app is writing a photo, remembered while it is in front: Android may end the process meanwhile. */
internal class PendingCapture(private val photo: TakePlanPhoto, private val saved: SavedStateHandle) {
    /** Null when the phone has no room for a photo. One asked for before is given up. */
    suspend fun start(): String? {
        giveUp()
        return photo.start()?.also { saved[KEY] = it }
    }

    /** The photo taken, once. */
    fun take(): String? = saved.remove<String>(KEY)

    suspend fun giveUp() {
        take()?.let { photo.giveUp(it) }
    }

    private companion object {
        const val KEY = "plan-capture"
    }
}
