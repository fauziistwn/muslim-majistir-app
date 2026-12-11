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

    companion object {
        const val DEFAULT_LAT = -6.9175
        const val DEFAULT_LNG = 107.6191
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

        // Minta lokasi GPS aktif terbaru (bukan sekadar cache lama)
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