package com.example.muslimmajistir.ui.compass

import android.location.Location
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.muslimmajistir.R
import com.example.muslimmajistir.api.ApiConfig
import com.example.muslimmajistir.databinding.FragmentCompassBinding
import com.example.muslimmajistir.model.AladhanTimingsResponse
import com.example.muslimmajistir.utils.CompassSensorHelper
import com.example.muslimmajistir.utils.LocationHelper
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

class CompassFragment : Fragment() {

    private var _binding: FragmentCompassBinding? = null
    private val binding get() = _binding!!

    private lateinit var compassHelper: CompassSensorHelper
    private lateinit var locationHelper: LocationHelper

    private var currentQiblaBearing = 295.4f
    private var simulatedOffset = 0f

    // Default Bandung
    private var userLat = -6.9175
    private var userLng = 107.6191

    // Koordinat Ka'bah Mekkah
    private val kaabaLat = 21.422487
    private val kaabaLng = 39.826206

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCompassBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        locationHelper = LocationHelper(requireContext())
        setupCompassSensor()
        fetchRealUserLocation()

        binding.btnCalibrate.setOnClickListener {
            simulatedOffset = 0f
            Toast.makeText(requireContext(), "Sensor Dikalibrasi ke Utara Sejati", Toast.LENGTH_SHORT).show()
        }

        binding.btnRotateTest.setOnClickListener {
            simulatedOffset = if (simulatedOffset == 0f) 25f else 0f
        }
    }

    private fun fetchRealUserLocation() {
        locationHelper.getUserLocation { lat, lng, isSuccess ->
            userLat = lat
            userLng = lng

            compassHelper.userLat = lat
            compassHelper.userLng = lng

            if (isSuccess) {
                binding.tvLocation.text = String.format(Locale.getDefault(), "GPS: %.4f, %.4f", lat, lng)
            } else {
                binding.tvLocation.text = "Bandung, Jawa Barat (Default)"
            }

            // 1. Hitung Jarak Real ke Ka'bah
            updateKaabaDistanceCard(lat, lng)

            // 2. Load Jadwal Sholat Berikutnya + Zona Waktu (WIB/WITA/WIT)
            fetchNextPrayerTime(lat, lng)
        }
    }

    // Algorithma Hitung Jarak Lurus Titik GPS ke Ka'bah (Mekkah)
    private fun updateKaabaDistanceCard(lat: Double, lng: Double) {
        val userLoc = Location("userLoc").apply {
            latitude = lat
            longitude = lng
        }
        val kaabaLoc = Location("kaabaLoc").apply {
            latitude = kaabaLat
            longitude = kaabaLng
        }

        val distanceInMeters = userLoc.distanceTo(kaabaLoc)
        val distanceInKm = distanceInMeters / 1000f

        _binding?.tvKaabaDistance?.text = String.format(Locale.getDefault(), "%,.0f km", distanceInKm)
    }

    // Deteksi Zona Waktu Indonesia (WIB / WITA / WIT / Local)
    private fun getLocalTimezoneLabel(): String {
        val tz = TimeZone.getDefault()
        val tzId = tz.id

        return when {
            tzId.contains("Jakarta") || tzId.contains("Pontianak") || tz.rawOffset == 7 * 3600 * 1000 -> "WIB"
            tzId.contains("Makassar") || tzId.contains("Ujung_Pandang") || tz.rawOffset == 8 * 3600 * 1000 -> "WITA"
            tzId.contains("Jayapura") || tz.rawOffset == 9 * 3600 * 1000 -> "WIT"
            else -> tz.getDisplayName(false, TimeZone.SHORT, Locale.getDefault())
        }
    }

    private fun fetchNextPrayerTime(lat: Double, lng: Double) {
        val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
        val todayStr = dateFormat.format(Date())

        ApiConfig.getApiService().getTimingsByCoordinates(todayStr, lat, lng, 20)
            .enqueue(object : Callback<AladhanTimingsResponse> {
                override fun onResponse(
                    call: Call<AladhanTimingsResponse>,
                    response: Response<AladhanTimingsResponse>
                ) {
                    if (_binding == null) return
                    if (response.isSuccessful && response.body() != null) {
                        val timings = response.body()!!.data.timings
                        val tzLabel = getLocalTimezoneLabel()

                        val prayerMap = listOf(
                            "Subuh" to cleanTime(timings.fajr),
                            "Dzuhur" to cleanTime(timings.dhuhr),
                            "Ashar" to cleanTime(timings.asr),
                            "Maghrib" to cleanTime(timings.maghrib),
                            "Isya" to cleanTime(timings.isha)
                        )

                        determineNextPrayer(prayerMap, tzLabel)
                    } else {
                        _binding?.tvNextPrayerInfo?.text = "- / -"
                    }
                }

                override fun onFailure(call: Call<AladhanTimingsResponse>, t: Throwable) {
                    if (_binding == null) return
                    _binding?.tvNextPrayerInfo?.text = "Offline"
                }
            })
    }

    private fun cleanTime(rawTime: String): String {
        return rawTime.split(" ")[0]
    }

    private fun determineNextPrayer(prayers: List<Pair<String, String>>, tzLabel: String) {
        val now = Calendar.getInstance()
        val currentMillis = now.timeInMillis
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        var nextPrayerName = ""
        var nextPrayerTime = ""

        for ((name, timeStr) in prayers) {
            try {
                val parsedDate = timeFormat.parse(timeStr)
                if (parsedDate != null) {
                    val prayerCal = Calendar.getInstance().apply {
                        val temp = Calendar.getInstance().apply { time = parsedDate }
                        set(Calendar.HOUR_OF_DAY, temp.get(Calendar.HOUR_OF_DAY))
                        set(Calendar.MINUTE, temp.get(Calendar.MINUTE))
                        set(Calendar.SECOND, 0)
                    }

                    if (prayerCal.timeInMillis > currentMillis) {
                        nextPrayerName = name
                        nextPrayerTime = timeStr
                        break
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Jika semua sholat hari ini sudah lewat, sholat berikutnya adalah Subuh besok
        if (nextPrayerName.isEmpty()) {
            nextPrayerName = "Subuh"
            nextPrayerTime = prayers[0].second
        }

        _binding?.tvNextPrayerTitle?.text = "Next: $nextPrayerName"
        _binding?.tvNextPrayerInfo?.text = "$nextPrayerTime $tzLabel"
    }

    private fun setupCompassSensor() {
        compassHelper = CompassSensorHelper(requireContext()) { trueAzimuth, qiblaBearing ->
            currentQiblaBearing = qiblaBearing
            val effectiveAzimuth = (trueAzimuth + simulatedOffset + 360f) % 360f

            updateCompassUI(effectiveAzimuth, qiblaBearing)
        }
    }

    private fun updateCompassUI(azimuth: Float, qiblaBearing: Float) {
        binding.compassRose.rotation = -azimuth
        binding.qiblaNeedle.rotation = qiblaBearing - azimuth

        var diff = abs(azimuth - qiblaBearing)
        if (diff > 180) diff = 360 - diff

        val isAligned = diff < 4.0f

        binding.azimuthValue.text = String.format(Locale.getDefault(), "%.1f°", qiblaBearing)

        if (isAligned) {
            binding.alignmentPill.setBackgroundResource(R.drawable.bg_status_aligned_pill)
            binding.alignmentText.text = "Terkalibrasi • Arah Tepat"
            binding.alignmentText.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.on_primary_container_light)
            )
            binding.tvAzimuthSub.text = "Arah Barat Laut • Deviasi 0.0°"
        } else {
            binding.alignmentPill.setBackgroundResource(R.drawable.bg_status_misaligned_pill)
            binding.alignmentText.text = "Putar Perangkat ke Arah Kiblat"
            binding.alignmentText.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.on_secondary_container_light)
            )
            binding.tvAzimuthSub.text = String.format(Locale.getDefault(), "Arah Barat Laut • Deviasi %.1f°", diff)
        }
    }

    override fun onResume() {
        super.onResume()
        compassHelper.start()
    }

    override fun onPause() {
        super.onPause()
        compassHelper.stop()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}