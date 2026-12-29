package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class DeviceGeoPoint(
    val latitude: Double,
    val longitude: Double
)

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun getBestLastKnownLocation(context: Context): DeviceGeoPoint? {
        if (!hasLocationPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { manager.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || loc.accuracy < best.accuracy || loc.time > best.time + 120_000L) {
                best = loc
            }
        }
        return best?.let { DeviceGeoPoint(it.latitude, it.longitude) }
    }

    /**
     * Actively obtains the current GPS/Network location or falls back to last known location.
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentOrBestLocation(context: Context): DeviceGeoPoint? = withContext(Dispatchers.IO) {
        if (!hasLocationPermission(context)) return@withContext null
        val bestLast = getBestLastKnownLocation(context)
        if (bestLast != null) {
            // Return cached location immediately if fresh
            return@withContext bestLast
        }

        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext null

        suspendCancellableCoroutine { continuation ->
            var resumed = false
            val handler = Handler(Looper.getMainLooper())

            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (!resumed) {
                        resumed = true
                        runCatching { manager.removeUpdates(this) }
                        continuation.resume(DeviceGeoPoint(location.latitude, location.longitude))
                    }
                }
                override fun onProviderDisabled(provider: String) {}
                override fun onProviderEnabled(provider: String) {}
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            }

            val cancelRunnable = Runnable {
                if (!resumed) {
                    resumed = true
                    runCatching { manager.removeUpdates(listener) }
                    continuation.resume(getBestLastKnownLocation(context))
                }
            }

            try {
                val provider = when {
                    manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                    manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                    else -> LocationManager.PASSIVE_PROVIDER
                }
                manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                handler.postDelayed(cancelRunnable, 4000L)

                continuation.invokeOnCancellation {
                    handler.removeCallbacks(cancelRunnable)
                    runCatching { manager.removeUpdates(listener) }
                }
            } catch (e: Exception) {
                if (!resumed) {
                    resumed = true
                    handler.removeCallbacks(cancelRunnable)
                    continuation.resume(bestLast)
                }
            }
        }
    }

    /**
     * Exact Haversine distance in meters between two WGS84 coordinates.
     */
    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val sinLat = sin(dLat * 0.5)
        val sinLng = sin(dLng * 0.5)
        val a = sinLat * sinLat +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sinLng * sinLng
        val c = 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return r * c
    }

    fun formatDistanceArabic(meters: Double): String = formatDistance(meters, isEnglish = false)

    fun formatDistance(meters: Double, isEnglish: Boolean): String {
        val unitM = if (isEnglish) "m" else "م"
        val unitKm = if (isEnglish) "km" else "كم"
        return when {
            meters < 1000.0 -> "${meters.toInt()} $unitM"
            meters < 10_000.0 -> {
                val tenths = ((meters / 100.0) + 0.5).toInt()
                "${tenths / 10}.${tenths % 10} $unitKm"
            }
            else -> "${((meters / 1000.0) + 0.5).toInt()} $unitKm"
        }
    }
}
