package com.fernandocorreia.khepri.feature.planimport.domain.usecase

import com.fernandocorreia.khepri.core.common.PhotoCaptures
import javax.inject.Inject

/** Gives the camera app somewhere to write a photo of a plan, which [ReadPlan] deletes once read. */
class TakePlanPhoto @Inject constructor(private val captures: PhotoCaptures) {
    /** Null when the phone has no room for one. */
    suspend fun start(): String? = captures.create()

    /** No photo was taken after all. */
    suspend fun giveUp(uri: String) = captures.discard(uri)
}
