package com.swaraksha.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import android.util.Log
import com.google.android.gms.location.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * LocationModule
 *
 * Retrieves the device's current GPS location using FusedLocationProviderClient.
 * Falls back to last known location if fresh location is unavailable.
 *
 * Provides a Google Maps shareable link:
 *   https://maps.google.com/?q=lat,long
 */
class LocationModule(context: Context) {

    companion object {
        private const val TAG = "LocationModule"
        private const val LOCATION_TIMEOUT_MS = 5000L
    }

    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    /**
     * Fetch the current location. Returns null if unavailable.
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): LocationResult? {
        return suspendCancellableCoroutine { continuation ->
            var resumed = false

            val callback = object : LocationCallback() {
                override fun onLocationResult(locationResult: com.google.android.gms.location.LocationResult) {
                    fusedLocationClient.removeLocationUpdates(this)
                    val location = locationResult.lastLocation
                    if (location != null && !resumed) {
                        resumed = true
                        Log.d(TAG, "Fresh location: ${location.latitude}, ${location.longitude}")
                        continuation.resume(location.toLocationResult())
                    }
                }
            }

            val request = LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                LOCATION_TIMEOUT_MS
            ).apply {
                setMaxUpdates(1)
                setWaitForAccurateLocation(false)
            }.build()

            try {
                fusedLocationClient.requestLocationUpdates(
                    request, callback, Looper.getMainLooper()
                )

                // Timeout fallback: use last known location
                fusedLocationClient.lastLocation.addOnCompleteListener { task ->
                    if (!resumed) {
                        val location = task.result
                        resumed = true
                        if (location != null) {
                            Log.d(TAG, "Using last known location: ${location.latitude}, ${location.longitude}")
                            fusedLocationClient.removeLocationUpdates(callback)
                            continuation.resume(location.toLocationResult())
                        } else {
                            Log.w(TAG, "Location unavailable")
                            fusedLocationClient.removeLocationUpdates(callback)
                            continuation.resume(null)
                        }
                    }
                }

                continuation.invokeOnCancellation {
                    fusedLocationClient.removeLocationUpdates(callback)
                }

            } catch (e: SecurityException) {
                Log.e(TAG, "Location permission denied: ${e.message}")
                if (!resumed) {
                    resumed = true
                    continuation.resume(null)
                }
            }
        }
    }

    private fun Location.toLocationResult() = LocationResult(
        latitude = latitude,
        longitude = longitude,
        accuracy = accuracy,
        mapsLink = buildMapsLink(latitude, longitude)
    )

    private fun buildMapsLink(lat: Double, long: Double): String =
        "https://maps.google.com/?q=$lat,$long"
}

/**
 * Data class holding location information.
 */
data class LocationResult(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val mapsLink: String
)
