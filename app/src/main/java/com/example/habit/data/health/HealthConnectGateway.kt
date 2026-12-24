package com.example.habit.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectFeatures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.health.connect.client.HealthConnectClient

object HealthConnectGateway {
    fun status(context: Context): Availability =
        when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> Availability.Ready
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                Availability.NeedsInstallOrUpdate
            else -> Availability.Unavailable
        }

    suspend fun access(context: Context): HealthAccess = withContext(Dispatchers.IO) {
        try {
            val state = status(context)
            if (state != Availability.Ready) return@withContext HealthAccess(state)
            val client = HealthConnectClient.getOrCreate(context)
            fun supported(feature: Int) = client.features.getFeatureStatus(feature) ==
                HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
            HealthAccess(state, client.permissionController.getGrantedPermissions(),
                supported(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY),
                supported(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND))
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            HealthAccess(Availability.Ready, failed = true)
        }
    }
}
