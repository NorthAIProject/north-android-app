package com.fernandocorreia.khepri.core.health.read

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import com.fernandocorreia.khepri.core.common.HealthAvailability
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/** Health Connect on this phone: whether it is there, what it can do, and what the person allowed. */
@Singleton
internal class HealthConnectPhone @Inject constructor(@ApplicationContext private val context: Context) {
    /** Not made before it is needed: without Health Connect on the phone it cannot be, and it is tried again. */
    val client by lazy { HealthConnectClient.getOrCreate(context) }

    val app: String
        get() = context.packageName

    val availability: HealthAvailability
        get() =
            when (HealthConnectClient.getSdkStatus(context)) {
                HealthConnectClient.SDK_AVAILABLE -> HealthAvailability.Available
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.NeedsInstall
                else -> HealthAvailability.Unavailable
            }

    /** Whether it can do [feature], one of [HealthConnectFeatures]: not every version can do everything. */
    fun can(feature: Int): Boolean =
        availability == HealthAvailability.Available &&
            client.features.getFeatureStatus(feature) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    /** Every permission the person gave. Throws [HealthReadException]. */
    suspend fun allowed(): Set<String> = asking { client.permissionController.getGrantedPermissions() }

    /** The client throws security, remote, state and argument errors of its own; above this package they are one. */
    inline fun <T> asking(call: () -> T): T =
        try {
            call()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (expected: Exception) {
            throw HealthReadException(expected)
        }
}
