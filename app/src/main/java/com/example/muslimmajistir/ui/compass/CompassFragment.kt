package com.example.muslimmajistir.ui.compass

import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextClock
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
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

class CompassFragment : Fragment() {

    private var _binding: FragmentCompassBinding? = null
    private val binding get() = _binding!!

    private lateinit var compassHelper: CompassSensorHelper
    private lateinit var locationHelper: LocationHelper

    private val handler = Handler(Looper.getMainLooper())
    private val geocodeExecutor = Executors.newSingleThreadExecutor()
    private var activeCall: Call<AladhanTimingsResponse>? = null

    private var currentQiblaBearing = 295.4f
    private var lastRawAzimuth = 0f
    private var simulatedOffset = 0f

    // Default Bandung
    private var userLat = LocationHelper.DEFAULT_LAT
    private var userLng = LocationHelper.DEFAULT_LNG
    private var loadedLat: Double? = null
    private var loadedLng: Double? = null
    private var loadedIsCustom: Boolean? = null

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

        locationHelper = LocationHelper(requireContext().applicationContext)
        setupCompassSensor()
        fetchActiveLocation()

        binding.btnCalibrate.setOnClickListener {
            simulatedOffset = 0f
            val effectiveAzimuth = (lastRawAzimuth + 360f) % 360f
            updateCompassUI(effectiveAzimuth, currentQiblaBearing)
            context?.let {
                Toast.makeText(it, "Sensor Dikalibrasi ke Utara Sejati", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnRotateTest.setOnClickListener {
            simulatedOffset = if (simulatedOffset == 0f) 25f else 0f
            val effectiveAzimuth = (lastRawAzimuth + simulatedOffset + 360f) % 360f
            updateCompassUI(effectiveAzimuth, currentQiblaBearing)
        }
    }

    private fun fetchActiveLocation() {
        binding.tvLocation.text = getString(R.string.detecting_location)
        binding.tvKaabaDistance.text = "..."
        binding.tvNextPrayerInfo.text = getString(R.string.loading_text)

        locationHelper.getActiveLocation { lat, lng, isCustom, isGpsSuccess ->
            if (!isAdded || _binding == null) return@getActiveLocation

            userLat = lat
            userLng = lng
            loadedLat = lat
            loadedLng = lng
            loadedIsCustom = isCustom

            // Sinkronkan zona waktu jika layout memiliki komponen TextClock
            val (targetTz, _) = getTimezoneForCoordinates(lat, lng)
            updateTextClockTimezone(binding.root, targetTz.id)

            // Perbarui koordinat pada sensor kompas & langsung hitung ulang arah kiblatnya
            val updatedBearing = compassHelper.updateLocation(lat, lng)
            currentQiblaBearing = updatedBearing
            val effectiveAzimuth = (lastRawAzimuth + simulatedOffset + 360f) % 360f
            updateCompassUI(effectiveAzimuth, updatedBearing)

            if (isCustom || isGpsSuccess) {
                val cachedName = if (isCustom) locationHelper.getSavedLocationName() else null
                if (!cachedName.isNullOrBlank()) {
                    binding.tvLocation.text = cachedName
                } else {
                    binding.tvLocation.text = String.format(Locale.US, "%.4f, %.4f", lat, lng)
                    resolveAddressName(lat, lng, isCustom)
                }
            } else {
                binding.tvLocation.text = getString(R.string.default_location_bandung)
            }

            // 1. Hitung Jarak Real ke Ka'bah sesuai lokasi aktif
            updateKaabaDistanceCard(lat, lng)

            // 2. Load Jadwal Sholat Berikutnya + Zona Waktu sesuai koordinat lokasi
            fetchNextPrayerTime(lat, lng)
        }
    }

    private fun updateTextClockTimezone(root: View?, tzId: String) {
        if (root is TextClock) {
            root.timeZone = tzId
        } else if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                updateTextClockTimezone(root.getChildAt(i), tzId)
            }
        }
    }

    private fun resolveAddressName(lat: Double, lng: Double, isCustom: Boolean) {
        val ctx = context?.applicationContext ?: return
        val geocoder = Geocoder(ctx, Locale("id", "ID"))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(lat, lng, 1) { addresses ->
                if (!isAdded || _binding == null) return@getFromLocation
                val addressText = formatAddress(addresses.firstOrNull())
                if (isCustom) locationHelper.updateSavedLocationName(addressText)
                handler.post {
                    if (isAdded && _binding != null) {
                        _binding?.tvLocation?.text = addressText
                    }
                }
            }
        } else {
            geocodeExecutor.execute {
                try {
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(lat, lng, 1)
                    val addressText = formatAddress(addresses?.firstOrNull())
                    if (isCustom) locationHelper.updateSavedLocationName(addressText)
                    handler.post {
                        if (isAdded && _binding != null) {
                            _binding?.tvLocation?.text = addressText
                        }
                    }
                } catch (e: Exception) {
                    handler.post {
                        if (isAdded && _binding != null) {
                            _binding?.tvLocation?.text = String.format(Locale.US, "%.4f, %.4f", lat, lng)
                        }
                    }
                }
            }
        }
    }

    private fun formatAddress(address: Address?): String {
        if (address == null) return "Lokasi Pengguna Aktif"
        val district = address.subLocality ?: address.locality ?: ""
        val city = address.subAdminArea ?: address.adminArea ?: ""
        return when {
            district.isNotEmpty() && city.isNotEmpty() -> "$district, $city"
            city.isNotEmpty() -> city
            district.isNotEmpty() -> district
            else -> address.countryName ?: "Lokasi Terpilih"
        }
    }

    // Algoritma Hitung Jarak Lurus Titik Lokasi ke Ka'bah (Mekkah)
    private fun updateKaabaDistanceCard(lat: Double, lng: Double) {
        val userLoc = Location("userLoc").apply {
            latitude = lat
            longitude = lng
        }
        val kaabaLoc = Location("kaabaLoc").apply {
            latitude = kaabaLat
            longitude = lng
        }

        val distanceInMeters = userLoc.distanceTo(kaabaLoc)
        val distanceInKm = distanceInMeters / 1000f

        _binding?.tvKaabaDistance?.text = String.format(Locale.getDefault(), "%,.0f km", distanceInKm)
    }

    // Deteksi Zona Waktu (WIB / WITA / WIT / GMT±X) berdasarkan koordinat lokasi
    private fun getTimezoneForCoordinates(lat: Double, lng: Double): Pair<TimeZone, String> {
        val isIndonesia = lat in -11.5..6.5 && lng in 94.5..141.5
        if (isIndonesia) {
            return when {
                lng < 115.0 -> Pair(TimeZone.getTimeZone("GMT+07:00"), "WIB")
                lng < 130.0 -> Pair(TimeZone.getTimeZone("GMT+08:00"), "WITA")
                else -> Pair(TimeZone.getTimeZone("GMT+09:00"), "WIT")
            }
        }

        val offsetHours = (lng / 15.0).roundToInt().coerceIn(-12, 14)
        val sign = if (offsetHours >= 0) "+" else "-"
        val absHours = abs(offsetHours)
        val tzId = String.format(Locale.US, "GMT%s%02d:00", sign, absHours)
        val label = if (offsetHours == 0) "UTC" else "GMT$sign$absHours"
        return Pair(TimeZone.getTimeZone(tzId), label)
    }

    private fun fetchNextPrayerTime(lat: Double, lng: Double) {
        activeCall?.cancel()

        val (targetTz, tzLabel) = getTimezoneForCoordinates(lat, lng)
        val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).apply {
            timeZone = targetTz
        }
        val todayStr = dateFormat.format(Date())

        activeCall = ApiConfig.getApiService().getTimingsByCoordinates(todayStr, lat, lng, 20)
        activeCall?.enqueue(object : Callback<AladhanTimingsResponse> {
            override fun onResponse(
                call: Call<AladhanTimingsResponse>,
                response: Response<AladhanTimingsResponse>
            ) {
                if (!isAdded || _binding == null) return
                if (response.isSuccessful && response.body() != null) {
                    val timings = response.body()!!.data.timings

                    val prayerMap = listOf(
                        getString(R.string.prayer_fajr) to cleanTime(timings.fajr),
                        getString(R.string.prayer_dhuhr) to cleanTime(timings.dhuhr),
                        getString(R.string.prayer_asr) to cleanTime(timings.asr),
                        getString(R.string.prayer_maghrib) to cleanTime(timings.maghrib),
                        getString(R.string.prayer_isha) to cleanTime(timings.isha)
                    )

                    determineNextPrayer(prayerMap, targetTz, tzLabel)
                } else {
                    _binding?.tvNextPrayerInfo?.text = "- / -"
                }
            }

            override fun onFailure(call: Call<AladhanTimingsResponse>, t: Throwable) {
                if (call.isCanceled || !isAdded || _binding == null) return
                _binding?.tvNextPrayerInfo?.text = getString(R.string.offline_status)
            }
        })
    }

    private fun cleanTime(rawTime: String): String {
        return rawTime.split(" ")[0]
    }

    private fun determineNextPrayer(
        prayers: List<Pair<String, String>>,
        targetTz: TimeZone,
        tzLabel: String
    ) {
        val now = Calendar.getInstance(targetTz)
        val currentMillis = now.timeInMillis
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        var nextPrayerName = ""
        var nextPrayerTime = ""

        for ((name, timeStr) in prayers) {
            try {
                val parsedDate = timeFormat.parse(timeStr)
                if (parsedDate != null) {
                    val temp = Calendar.getInstance().apply { time = parsedDate }
                    val prayerCal = Calendar.getInstance(targetTz).apply {
                        set(Calendar.HOUR_OF_DAY, temp.get(Calendar.HOUR_OF_DAY))
                        set(Calendar.MINUTE, temp.get(Calendar.MINUTE))
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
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
            nextPrayerName = getString(R.string.prayer_fajr)
            nextPrayerTime = prayers[0].second
        }

        _binding?.tvNextPrayerTitle?.text = "Next: $nextPrayerName"
        _binding?.tvNextPrayerInfo?.text = "$nextPrayerTime $tzLabel"
    }

    private fun setupCompassSensor() {
        compassHelper = CompassSensorHelper(requireContext()) { trueAzimuth, qiblaBearing ->
            if (!isAdded || _binding == null) return@CompassSensorHelper
            lastRawAzimuth = trueAzimuth
            currentQiblaBearing = qiblaBearing
            val effectiveAzimuth = (trueAzimuth + simulatedOffset + 360f) % 360f

            updateCompassUI(effectiveAzimuth, qiblaBearing)
        }
    }

    private fun getCardinalDirectionLabel(bearing: Float): String {
        val normalized = (bearing + 360f) % 360f
        return when {
            normalized >= 337.5f || normalized < 22.5f -> "Utara"
            normalized < 67.5f -> "Timur Laut"
            normalized < 112.5f -> "Timur"
            normalized < 157.5f -> "Tenggara"
            normalized < 202.5f -> "Selatan"
            normalized < 247.5f -> "Barat Daya"
            normalized < 292.5f -> "Barat"
            else -> "Barat Laut"
        }
    }

    private fun updateCompassUI(azimuth: Float, qiblaBearing: Float) {
        val ctx = context ?: return
        binding.compassRose.rotation = -azimuth
        binding.qiblaNeedle.rotation = qiblaBearing - azimuth

        var diff = abs(azimuth - qiblaBearing)
        if (diff > 180) diff = 360 - diff

        val isAligned = diff < 4.0f
        val cardinalLabel = getCardinalDirectionLabel(qiblaBearing)

        binding.azimuthValue.text = String.format(Locale.getDefault(), "%.1f°", qiblaBearing)

        if (isAligned) {
            binding.alignmentPill.setBackgroundResource(R.drawable.bg_status_aligned_pill)
            binding.alignmentText.text = getString(R.string.aligned_qibla_status)
            binding.alignmentText.setTextColor(
                ContextCompat.getColor(ctx, R.color.on_primary_container_light)
            )
            binding.tvAzimuthSub.text = "Arah $cardinalLabel • Deviasi 0.0°"
        } else {
            binding.alignmentPill.setBackgroundResource(R.drawable.bg_status_misaligned_pill)
            binding.alignmentText.text = getString(R.string.align_qibla_prompt)
            binding.alignmentText.setTextColor(
                ContextCompat.getColor(ctx, R.color.on_secondary_container_light)
            )
            binding.tvAzimuthSub.text = String.format(
                Locale.getDefault(),
                "Arah %s • Deviasi %.1f°",
                cardinalLabel,
                diff
            )
        }
    }

    override fun onResume() {
        super.onResume()
        compassHelper.start()

        // Deteksi otomatis jika lokasi baru saja dipindahkan atau di-reset dari tab Peta / Jadwal
        if (::locationHelper.isInitialized && loadedIsCustom != null) {
            val currentCustom = locationHelper.isUsingCustomLocation()
            val savedCoords = locationHelper.getSavedCustomCoordinates()
            val hasChanged = if (currentCustom && savedCoords != null) {
                loadedIsCustom != true || loadedLat != savedCoords.first || loadedLng != savedCoords.second
            } else {
                loadedIsCustom == true
            }

            if (hasChanged) {
                fetchActiveLocation()
            }
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) {
            compassHelper.stop()
        } else {
            onResume()
        }
    }

    override fun onPause() {
        super.onPause()
        compassHelper.stop()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        activeCall?.cancel()
        handler.removeCallbacksAndMessages(null)
        geocodeExecutor.shutdownNow()
        _binding = null
    }
}