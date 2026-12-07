package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.domain.model.UserLocation
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

class LocationService(private val context: Context) {

    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)

    fun hasLocationPermission(): Boolean {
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
    suspend fun fetchCurrentLocation(): UserLocation? {
        if (!hasLocationPermission()) return null

        val cts = CancellationTokenSource()
        val coords = suspendCancellableCoroutine<Pair<Double, Double>?> { cont ->
            cont.invokeOnCancellation { cts.cancel() }
            fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        cont.resume(loc.latitude to loc.longitude)
                    } else {
                        fusedClient.lastLocation
                            .addOnSuccessListener { last ->
                                if (last != null) {
                                    cont.resume(last.latitude to last.longitude)
                                } else {
                                    cont.resume(null)
                                }
                            }
                            .addOnFailureListener { cont.resume(null) }
                    }
                }
                .addOnFailureListener {
                    fusedClient.lastLocation
                        .addOnSuccessListener { last ->
                            cont.resume(last?.let { it.latitude to it.longitude })
                        }
                        .addOnFailureListener { cont.resume(null) }
                }
        } ?: return null

        val (lat, lon) = coords
        val label = reverseGeocode(lat, lon)
        val tzId = if (lat in 20.3..26.7 && lon in 88.0..92.8) {
            "Asia/Dhaka"
        } else {
            java.util.TimeZone.getDefault().id
        }
        return UserLocation(
            latitude = lat,
            longitude = lon,
            cityNameBn = label ?: String.format(Locale.US, "%.4f, %.4f", lat, lon),
            cityNameEn = label ?: String.format(Locale.US, "%.4f, %.4f", lat, lon),
            timeZoneId = tzId,
            isGps = true
        )
    }

    private suspend fun reverseGeocode(lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        try {
            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1) { addresses ->
                        cont.resume(formatAddress(addresses.firstOrNull()))
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(lat, lon, 1)
                formatAddress(addresses?.firstOrNull())
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun formatAddress(address: Address?): String? {
        if (address == null) return null
        val area = address.subLocality ?: address.thoroughfare
        val city = address.locality ?: address.subAdminArea ?: address.adminArea
        return listOfNotNull(area, city).distinct().joinToString(", ").ifBlank { null }
    }
}
