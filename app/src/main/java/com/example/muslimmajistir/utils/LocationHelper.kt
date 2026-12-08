package com.example.muslimmajistir.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices

class LocationHelper(private val context: Context) {

    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    // Koordinat Default: Bandung, Jawa Barat
    private val defaultLat = -6.9175
    private val defaultLng = 107.6191

    fun getUserLocation(onLocationResult: (lat: Double, lng: Double, isSuccess: Boolean) -> Unit) {
        val fineLocationPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        )
        val coarseLocationPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (fineLocationPermission == PackageManager.PERMISSION_GRANTED ||
            coarseLocationPermission == PackageManager.PERMISSION_GRANTED
        ) {
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location: Location? ->
                    if (location != null) {
                        onLocationResult(location.latitude, location.longitude, true)
                    } else {
                        // Jika GPS baru dinyalakan dan lokasi null
                        onLocationResult(defaultLat, defaultLng, false)
                    }
                }
                .addOnFailureListener {
                    onLocationResult(defaultLat, defaultLng, false)
                }
        } else {
            // Izin belum diberikan, gunakan lokasi default
            onLocationResult(defaultLat, defaultLng, false)
        }
    }
}