package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class RouteGeoPoint(
    val latitude: Double,
    val longitude: Double,
    val timestampMs: Long,
    val accuracyMeters: Float
)

data class GpsRunState(
    val isTrackingGps: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val gpsDistanceKm: Float = 0f,
    val lastSpeedKmh: Float = 0f,
    val accuracyMeters: Float = 0f,
    val calibratedStrideMeters: Float = 0.762f,
    val routePoints: List<RouteGeoPoint> = emptyList(),
    val gpsFixStatus: String = "Offline Stride Ready"
)

object GeoDistanceCalculator {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    fun isValidMovementDelta(deltaMeters: Double, accuracyMeters: Float): Boolean {
        if (accuracyMeters > 40f) return false
        return deltaMeters in 2.5..120.0
    }
}

class GpsRunTracker private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("nexora_gps_run", Context.MODE_PRIVATE)
    private val fusedClient = LocationServices.getFusedLocationProviderClient(appContext)

    private val _state = MutableStateFlow(loadPersistedState())
    val state: StateFlow<GpsRunState> = _state.asStateFlow()

    private var sessionStartSteps = -1

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            val point = RouteGeoPoint(
                latitude = loc.latitude,
                longitude = loc.longitude,
                timestampMs = loc.time,
                accuracyMeters = loc.accuracy
            )
            appendGpsPoint(point, loc.speed * 3.6f)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: GpsRunTracker? = null

        fun getInstance(context: Context): GpsRunTracker {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: GpsRunTracker(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun startGpsRun(currentStepsToday: Int): Boolean {
        if (!hasLocationPermission()) {
            _state.value = _state.value.copy(
                hasLocationPermission = false,
                isTrackingGps = false,
                gpsFixStatus = "Location permission needed for live route map"
            )
            return false
        }

        rolloverIfNewDay()
        if (sessionStartSteps < 0) sessionStartSteps = currentStepsToday

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
            .setMinUpdateIntervalMillis(1500L)
            .setMinUpdateDistanceMeters(3f)
            .build()

        return try {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
            _state.value = _state.value.copy(
                isTrackingGps = true,
                hasLocationPermission = true,
                gpsFixStatus = "GPS + Hardware Sensor Hybrid Active"
            )
            true
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                isTrackingGps = false,
                gpsFixStatus = "Offline Stride Fallback (${e.localizedMessage ?: "GPS unavailable"})"
            )
            false
        }
    }

    fun stopGpsRun() {
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
        _state.value = _state.value.copy(
            isTrackingGps = false,
            gpsFixStatus = if (_state.value.routePoints.isNotEmpty()) "Route Saved Offline" else "Offline Stride Ready"
        )
    }

    fun clearTodayRoute() {
        val today = LocalDate.now().toString()
        prefs.edit()
            .remove("points_$today")
            .putFloat("dist_$today", 0f)
            .apply()
        _state.value = _state.value.copy(
            gpsDistanceKm = 0f,
            routePoints = emptyList()
        )
    }

    private fun appendGpsPoint(point: RouteGeoPoint, speedKmh: Float) {
        rolloverIfNewDay()
        val today = LocalDate.now().toString()
        val currentPoints = _state.value.routePoints.toMutableList()
        val last = currentPoints.lastOrNull()

        var addedMeters = 0.0
        if (last == null) {
            currentPoints.add(point)
        } else {
            val d = GeoDistanceCalculator.haversineMeters(
                last.latitude, last.longitude,
                point.latitude, point.longitude
            )
            if (GeoDistanceCalculator.isValidMovementDelta(d, point.accuracyMeters)) {
                addedMeters = d
                currentPoints.add(point)
            }
        }

        // Keep route bounded for low memory
        if (currentPoints.size > 600) {
            currentPoints.removeAt(0)
        }

        val newDistKm = _state.value.gpsDistanceKm + (addedMeters / 1000.0).toFloat()

        // Dynamically calibrate offline stride length when GPS & steps progress together
        var stride = _state.value.calibratedStrideMeters
        val stepsNow = StepTracker.getInstance(appContext).stepStats.value.stepsToday
        val deltaSteps = if (sessionStartSteps >= 0) stepsNow - sessionStartSteps else 0
        if (deltaSteps >= 80 && newDistKm >= 0.05f) {
            val estimatedStride = (newDistKm * 1000f) / deltaSteps.toFloat()
            if (estimatedStride in 0.45f..1.25f) {
                stride = (stride * 0.6f) + (estimatedStride * 0.4f)
                prefs.edit().putFloat("calibrated_stride", stride).apply()
                StepTracker.getInstance(appContext).updateCalibratedStride(stride)
            }
        }

        val serialized = currentPoints.joinToString(";") {
            "${it.latitude},${it.longitude},${it.timestampMs},${it.accuracyMeters}"
        }
        prefs.edit()
            .putString("last_day", today)
            .putFloat("dist_$today", newDistKm)
            .putString("points_$today", serialized)
            .apply()

        _state.value = _state.value.copy(
            hasLocationPermission = true,
            gpsDistanceKm = newDistKm,
            lastSpeedKmh = speedKmh.coerceAtLeast(0f),
            accuracyMeters = point.accuracyMeters,
            calibratedStrideMeters = stride,
            routePoints = currentPoints,
            gpsFixStatus = "GPS Locked (±${point.accuracyMeters.toInt()}m) • Saved Offline"
        )
    }

    private fun rolloverIfNewDay() {
        val today = LocalDate.now().toString()
        val lastDay = prefs.getString("last_day", today)
        if (lastDay != today) {
            prefs.edit().putString("last_day", today).apply()
            _state.value = loadPersistedState()
        }
    }

    private fun loadPersistedState(): GpsRunState {
        val today = LocalDate.now().toString()
        val dist = prefs.getFloat("dist_$today", 0f)
        val stride = prefs.getFloat("calibrated_stride", 0.762f)
        val rawPoints = prefs.getString("points_$today", "").orEmpty()
        val parsed = rawPoints.split(";").mapNotNull { token ->
            val parts = token.split(",")
            if (parts.size >= 4) {
                val lat = parts[0].toDoubleOrNull()
                val lng = parts[1].toDoubleOrNull()
                val ts = parts[2].toLongOrNull() ?: 0L
                val acc = parts[3].toFloatOrNull() ?: 15f
                if (lat != null && lng != null) RouteGeoPoint(lat, lng, ts, acc) else null
            } else null
        }
        return GpsRunState(
            hasLocationPermission = hasLocationPermission(),
            gpsDistanceKm = dist,
            calibratedStrideMeters = stride,
            routePoints = parsed,
            gpsFixStatus = if (parsed.isNotEmpty()) "Offline Route Ready" else "Offline Stride Ready"
        )
    }
}
