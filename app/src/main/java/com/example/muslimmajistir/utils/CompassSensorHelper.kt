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
    private val onSensorChanged: (trueAzimuth: Float, qiblaBearing: Float) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    var userLat: Double = LocationHelper.DEFAULT_LAT
    var userLng: Double = LocationHelper.DEFAULT_LNG

    private var lastTrueAzimuth: Float = 0f
    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private var hasGravity = false
    private var hasGeomagnetic = false

    companion object {
        private const val KAABA_LAT = 21.422487
        private const val KAABA_LNG = 39.826206
    }

    fun start() {
        if (rotationSensor != null) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            accelerometer?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
            magnetometer?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    /**
     * Memperbarui koordinat lokasi kompas (GPS / Default / Dipindahkan)
     * dan langsung menghitung ulang sudut arah kiblat terbaru.
     */
    fun updateLocation(lat: Double, lng: Double): Float {
        userLat = lat
        userLng = lng
        val newQiblaBearing = calculateQiblaBearing(lat, lng)
        onSensorChanged(lastTrueAzimuth, newQiblaBearing)
        return newQiblaBearing
    }

    /**
     * Menghitung sudut arah kiblat (0° - 360° dari Utara Sejati) berdasarkan koordinat aktif.
     */
    fun calculateQiblaBearing(lat: Double = userLat, lng: Double = userLng): Float {
        val userLatRad = Math.toRadians(lat)
        val userLngRad = Math.toRadians(lng)
        val kaabaLatRad = Math.toRadians(KAABA_LAT)
        val kaabaLngRad = Math.toRadians(KAABA_LNG)

        val deltaLng = kaabaLngRad - userLngRad
        val y = sin(deltaLng) * cos(kaabaLatRad)
        val x = cos(userLatRad) * sin(kaabaLatRad) -
                sin(userLatRad) * cos(kaabaLatRad) * cos(deltaLng)

        val bearingDeg = Math.toDegrees(atan2(y, x))
        return ((bearingDeg + 360.0) % 360.0).toFloat()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return

        var magneticAzimuth: Float? = null

        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            val rotationMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            SensorManager.getOrientation(rotationMatrix, orientation)
            magneticAzimuth = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
        } else {
            val alpha = 0.8f
            if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                gravity[0] = alpha * gravity[0] + (1 - alpha) * event.values[0]
                gravity[1] = alpha * gravity[1] + (1 - alpha) * event.values[1]
                gravity[2] = alpha * gravity[2] + (1 - alpha) * event.values[2]
                hasGravity = true
            } else if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                geomagnetic[0] = alpha * geomagnetic[0] + (1 - alpha) * event.values[0]
                geomagnetic[1] = alpha * geomagnetic[1] + (1 - alpha) * event.values[1]
                geomagnetic[2] = alpha * geomagnetic[2] + (1 - alpha) * event.values[2]
                hasGeomagnetic = true
            }

            if (hasGravity && hasGeomagnetic) {
                val r = FloatArray(9)
                val i = FloatArray(9)
                if (SensorManager.getRotationMatrix(r, i, gravity, geomagnetic)) {
                    val orientation = FloatArray(3)
                    SensorManager.getOrientation(r, orientation)
                    magneticAzimuth = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                }
            }
        }

        magneticAzimuth?.let { rawAzimuth ->
            // Koreksi deklinasi magnetik bumi sesuai koordinat lokasi aktif
            val geoField = GeomagneticField(
                userLat.toFloat(),
                userLng.toFloat(),
                0f,
                System.currentTimeMillis()
            )
            val trueAzimuth = (rawAzimuth + geoField.declination + 360f) % 360f
            lastTrueAzimuth = trueAzimuth

            val qiblaBearing = calculateQiblaBearing(userLat, userLng)
            onSensorChanged(trueAzimuth, qiblaBearing)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Tidak diperlukan penanganan khusus
    }
}