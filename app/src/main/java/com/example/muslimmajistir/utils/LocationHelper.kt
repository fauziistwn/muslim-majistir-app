package com.example.muslimmajistir.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

class LocationHelper(private val context: Context) {

    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
    private val prefs = context.getSharedPreferences("muslim_majistir_location", Context.MODE_PRIVATE)

    companion object {
        const val DEFAULT_LAT = -6.9175
        const val DEFAULT_LNG = 107.6191

        private const val KEY_IS_CUSTOM = "is_custom_location"
        private const val KEY_CUSTOM_LAT = "custom_lat"
        private const val KEY_CUSTOM_LNG = "custom_lng"
        private const val KEY_CUSTOM_NAME = "custom_name"
    }

    fun saveCustomLocation(lat: Double, lng: Double, name: String?) {
        prefs.edit().apply {
            putBoolean(KEY_IS_CUSTOM, true)
            putString(KEY_CUSTOM_LAT, lat.toString())
            putString(KEY_CUSTOM_LNG, lng.toString())
            if (!name.isNullOrBlank()) {
                putString(KEY_CUSTOM_NAME, name)
            } else {
                remove(KEY_CUSTOM_NAME)
            }
            apply()
        }
    }

    fun updateSavedLocationName(name: String) {
        if (isUsingCustomLocation()) {
            prefs.edit().putString(KEY_CUSTOM_NAME, name).apply()
        }
    }

    fun clearCustomLocation() {
        prefs.edit().apply {
            putBoolean(KEY_IS_CUSTOM, false)
            remove(KEY_CUSTOM_LAT)
            remove(KEY_CUSTOM_LNG)
            remove(KEY_CUSTOM_NAME)
            apply()
        }
    }

    fun isUsingCustomLocation(): Boolean {
        return prefs.getBoolean(KEY_IS_CUSTOM, false)
    }

    fun getSavedCustomCoordinates(): Pair<Double, Double>? {
        if (!isUsingCustomLocation()) return null
        val lat = prefs.getString(KEY_CUSTOM_LAT, null)?.toDoubleOrNull() ?: return null
        val lng = prefs.getString(KEY_CUSTOM_LNG, null)?.toDoubleOrNull() ?: return null
        return Pair(lat, lng)
    }

    fun getSavedLocationName(): String? {
        return prefs.getString(KEY_CUSTOM_NAME, null)
    }

    /**
     * Mengambil lokasi aktif: jika pengguna memindahkan pin lokasi, gunakan koordinat tersebut;
     * jika tidak (atau setelah Reset), ambil lokasi GPS pengguna saat ini.
     */
    fun getActiveLocation(
        onResult: (lat: Double, lng: Double, isCustom: Boolean, isGpsSuccess: Boolean) -> Unit
    ) {
        val customCoords = getSavedCustomCoordinates()
        if (customCoords != null) {
            onResult(customCoords.first, customCoords.second, true, true)
            return
        }

        getUserLocation { lat, lng, isSuccess ->
            onResult(lat, lng, false, isSuccess)
        }
    }

    @SuppressLint("MissingPermission")
    fun getUserLocation(onResult: (lat: Double, lng: Double, isSuccess: Boolean) -> Unit) {
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            onResult(DEFAULT_LAT, DEFAULT_LNG, false)
            return
        }

        val cancellationToken = CancellationTokenSource()

        fusedLocationClient.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            cancellationToken.token
        ).addOnSuccessListener { location ->
            if (location != null) {
                onResult(location.latitude, location.longitude, true)
            } else {
                fallbackToLastLocation(onResult)
            }
        }.addOnFailureListener {
            fallbackToLastLocation(onResult)
        }
    }

    @SuppressLint("MissingPermission")
    private fun fallbackToLastLocation(onResult: (lat: Double, lng: Double, isSuccess: Boolean) -> Unit) {
        fusedLocationClient.lastLocation
            .addOnSuccessListener { lastLoc ->
                if (lastLoc != null) {
                    onResult(lastLoc.latitude, lastLoc.longitude, true)
                } else {
                    onResult(DEFAULT_LAT, DEFAULT_LNG, false)
                }
            }
            .addOnFailureListener {
                onResult(DEFAULT_LAT, DEFAULT_LNG, false)
            }
    }
}