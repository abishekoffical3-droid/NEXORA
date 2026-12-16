package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

enum class HealthConnectSdkState {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthConnectSnapshot(
    val syncedAtMillis: Long = System.currentTimeMillis(),
    val stepsToday: Long = 0L,
    val activeCaloriesKcal: Int = 0,
    val totalCaloriesKcal: Int = 0,
    val lastNightSleepHours: Float = 0f,
    val dataSources: List<String> = emptyList()
)

class HealthConnectManager(private val context: Context) {

    private val appContext = context.applicationContext

    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class)
    )

    fun getSdkState(): HealthConnectSdkState {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectSdkState.UNAVAILABLE
        }
        return try {
            when (HealthConnectClient.getSdkStatus(appContext)) {
                HealthConnectClient.SDK_AVAILABLE -> HealthConnectSdkState.AVAILABLE
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectSdkState.UPDATE_REQUIRED
                else -> HealthConnectSdkState.UNAVAILABLE
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Health Connect SDK check failed", e)
            HealthConnectSdkState.UNAVAILABLE
        }
    }

    private fun getClientOrNull(): HealthConnectClient? {
        if (getSdkState() != HealthConnectSdkState.AVAILABLE) return null
        return try {
            HealthConnectClient.getOrCreate(appContext)
        } catch (e: Throwable) {
            Log.w(TAG, "HealthConnectClient.getOrCreate failed", e)
            null
        }
    }

    suspend fun hasAllPermissions(): Boolean = withContext(Dispatchers.IO) {
        val client = getClientOrNull() ?: return@withContext false
        return@withContext try {
            val granted = client.permissionController.getGrantedPermissions()
            granted.containsAll(requiredPermissions)
        } catch (e: Exception) {
            Log.w(TAG, "Failed checking Health Connect permissions", e)
            false
        }
    }

    suspend fun syncTodayHealthData(): Result<HealthConnectSnapshot> = withContext(Dispatchers.IO) {
        val client = getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Health Connect is unavailable on this device."))

        return@withContext try {
            val granted = client.permissionController.getGrantedPermissions()
            if (granted.none { it in requiredPermissions }) {
                return@withContext Result.failure(SecurityException("Health Connect read permissions not granted yet."))
            }

            val zone = ZoneId.systemDefault()
            val startOfDay = LocalDate.now().atStartOfDay(zone).toInstant()
            val now = Instant.now()

            val aggregateResponse = client.aggregate(
                AggregateRequest(
                    metrics = setOf(
                        StepsRecord.COUNT_TOTAL,
                        ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                        TotalCaloriesBurnedRecord.ENERGY_TOTAL
                    ),
                    timeRangeFilter = TimeRangeFilter.between(startOfDay, now)
                )
            )

            val steps = aggregateResponse[StepsRecord.COUNT_TOTAL] ?: 0L
            val activeKcal = aggregateResponse[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories?.roundToInt() ?: 0
            val totalKcal = aggregateResponse[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories?.roundToInt() ?: 0
            val origins = aggregateResponse.dataOrigins.map { it.packageName }.distinct()

            // Read sleep sessions ending within the last 36 hours
            val sleepStartWindow = now.minus(Duration.ofHours(36))
            val sleepHours = if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
                val sleepResponse = client.readRecords(
                    ReadRecordsRequest(
                        recordType = SleepSessionRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(sleepStartWindow, now)
                    )
                )
                val totalMinutes = sleepResponse.records.sumOf { record ->
                    Duration.between(record.startTime, record.endTime).toMinutes().coerceAtLeast(0L)
                }
                ((totalMinutes / 60f) * 10f).roundToInt() / 10f
            } else {
                0f
            }

            Result.success(
                HealthConnectSnapshot(
                    syncedAtMillis = System.currentTimeMillis(),
                    stepsToday = steps,
                    activeCaloriesKcal = activeKcal,
                    totalCaloriesKcal = totalKcal,
                    lastNightSleepHours = sleepHours,
                    dataSources = origins
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Health Connect sync error", e)
            Result.failure(e)
        }
    }

    fun buildHealthConnectStoreIntent(): Intent {
        val providerPackage = "com.google.android.apps.healthdata"
        val uriString = "market://details?id=$providerPackage&url=healthconnect%3A%2F%2Fonboarding"
        return Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
            setPackage("com.android.vending")
            putExtra("overlay", true)
            putExtra("callerId", appContext.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    companion object {
        private const val TAG = "HealthConnectManager"
    }
}
