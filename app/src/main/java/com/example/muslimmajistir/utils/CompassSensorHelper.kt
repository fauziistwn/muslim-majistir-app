package com.example.muslimmajistir.utils

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class CompassSensorHelper(
    context: Context,
    private val onAzimuthChanged: (azimuth: Float, qiblaDegree: Float) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private var gravity: FloatArray? = null
    private var geomagnetic: FloatArray? = null

    // Lintang & Bujur Kakbah
    private val kaabaLat = 21.4225
    private val kaabaLng = 39.8262

    // Default koordinat Bandung jika GPS belum siap
    var userLat: Double = -6.9175
    var userLng: Double = 107.6191

    fun start() {
        accelerometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        magnetometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return

        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            gravity = event.values
        }
        if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
            geomagnetic = event.values
        }

        if (gravity != null && geomagnetic != null) {
            val r = FloatArray(9)
            val i = FloatArray(9)

            if (SensorManager.getRotationMatrix(r, i, gravity, geomagnetic)) {
                val orientation = FloatArray(3)
                SensorManager.getOrientation(r, orientation)

                val azimuthInRadians = orientation[0]
                var azimuthInDegrees = Math.toDegrees(azimuthInRadians.toDouble()).toFloat()
                if (azimuthInDegrees < 0) {
                    azimuthInDegrees += 360f
                }

                val qiblaDegree = calculateQiblaDegree(userLat, userLng)
                onAzimuthChanged(azimuthInDegrees, qiblaDegree)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // Rumus Trigonometri Bola untuk Menghitung Sudut Kiblat dari Koordinat Pengguna
    private fun calculateQiblaDegree(lat: Double, lng: Double): Float {
        val userLatRad = Math.toRadians(lat)
        val userLngRad = Math.toRadians(lng)
        val kaabaLatRad = Math.toRadians(kaabaLat)
        val kaabaLngRad = Math.toRadians(kaabaLng)

        val deltaLng = kaabaLngRad - userLngRad

        val y = sin(deltaLng)
        val x = cos(userLatRad) * Math.tan(kaabaLatRad) - sin(userLatRad) * cos(deltaLng)

        var qiblaRad = atan2(y, x)
        var qiblaDeg = Math.toDegrees(qiblaRad).toFloat()
        if (qiblaDeg < 0) {
            qiblaDeg += 360f
        }
        return qiblaDeg
    }
}