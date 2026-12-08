package com.example.muslimmajistir.utils

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class CompassSensorHelper(
    context: Context,
    private val onCompassUpdated: (trueAzimuth: Float, qiblaBearing: Float) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationVectorSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private var gravity = FloatArray(3)
    private var geomagnetic = FloatArray(3)

    // Koordinat Ka'bah Mekkah
    private val kaabaLat = 21.422487
    private val kaabaLng = 39.826206

    // Default Koordinat Bandung
    var userLat: Double = -6.9175
        set(value) {
            field = value
            updateGeomagneticField()
        }
    var userLng: Double = 107.6191
        set(value) {
            field = value
            updateGeomagneticField()
        }

    private var magneticDeclination = 0f
    private var smoothedAzimuth = 0f
    private val alpha = 0.15f // Koefisien filter kehalusan (0.1 - 0.2 ideal)

    init {
        updateGeomagneticField()
    }

    private fun updateGeomagneticField() {
        try {
            val geoField = GeomagneticField(
                userLat.toFloat(),
                userLng.toFloat(),
                0f,
                System.currentTimeMillis()
            )
            magneticDeclination = geoField.declination
        } catch (e: Exception) {
            magneticDeclination = 0f
        }
    }

    fun start() {
        if (rotationVectorSensor != null) {
            sensorManager.registerListener(this, rotationVectorSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            accelerometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
            magnetometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return

        var rawAzimuth = 0f

        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            val rotationMatrix = FloatArray(9)
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            val orientation = FloatArray(3)
            SensorManager.getOrientation(rotationMatrix, orientation)
            rawAzimuth = Math.toDegrees(orientation[0].toDouble()).toFloat()
        } else {
            if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                gravity = lowPassFilter(event.values.clone(), gravity)
            }
            if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                geomagnetic = lowPassFilter(event.values.clone(), geomagnetic)
            }

            val r = FloatArray(9)
            val i = FloatArray(9)
            if (SensorManager.getRotationMatrix(r, i, gravity, geomagnetic)) {
                val orientation = FloatArray(3)
                SensorManager.getOrientation(r, orientation)
                rawAzimuth = Math.toDegrees(orientation[0].toDouble()).toFloat()
            }
        }

        // Normalisasi ke rentang 0..360
        val magneticAzimuth = (rawAzimuth + 360f) % 360f

        // Koreksi ke Utara Sejati (True North) menggunakan Deklinasi Magnetik
        val trueAzimuth = (magneticAzimuth + magneticDeclination + 360f) % 360f

        // Haluskan pergerakan agar jarum tidak bergetar (Low-Pass Filter Angle)
        val filteredAzimuth = smoothAngle(trueAzimuth)

        // Hitung sudut Kiblat presisi dari titik lokasi pengguna
        val qiblaBearing = calculateQiblaBearing(userLat, userLng)

        onCompassUpdated(filteredAzimuth, qiblaBearing)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // Algoritma Smoothing Sinyal Sudut tanpa bug perlompatan 360 ke 0
    private fun smoothAngle(target: Float): Float {
        var diff = target - smoothedAzimuth
        while (diff < -180) diff += 360
        while (diff > 180) diff -= 360
        smoothedAzimuth += alpha * diff
        return (smoothedAzimuth + 360f) % 360f
    }

    private fun lowPassFilter(input: FloatArray, output: FloatArray): FloatArray {
        for (i in input.indices) {
            output[i] = output[i] + alpha * (input[i] - output[i])
        }
        return output
    }

    // Rumus Trigonometri Bola (Great-Circle Bearing) untuk Arah Kiblat
    fun calculateQiblaBearing(lat: Double, lng: Double): Float {
        val uLatRad = Math.toRadians(lat)
        val uLngRad = Math.toRadians(lng)
        val kLatRad = Math.toRadians(kaabaLat)
        val kLngRad = Math.toRadians(kaabaLng)

        val deltaLng = kLngRad - uLngRad

        val y = sin(deltaLng)
        val x = cos(uLatRad) * Math.tan(kLatRad) - sin(uLatRad) * cos(deltaLng)

        val qiblaRad = atan2(y, x)
        var qiblaDeg = Math.toDegrees(qiblaRad).toFloat()
        return (qiblaDeg + 360f) % 360f
    }
}