package com.example.muslimmajistir.ui.prayer

import android.Manifest
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.muslimmajistir.R
import com.example.muslimmajistir.api.ApiConfig
import com.example.muslimmajistir.data.model.NotificationMode
import com.example.muslimmajistir.data.model.PrayerItem
import com.example.muslimmajistir.data.preferences.PreferenceManager
import com.example.muslimmajistir.databinding.FragmentPrayerBinding
import com.example.muslimmajistir.model.AladhanTimingsResponse
import com.example.muslimmajistir.utils.AdhanNotificationHelper
import com.example.muslimmajistir.utils.LocationHelper
import com.example.muslimmajistir.utils.SettingsDialogHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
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

class PrayerFragment : Fragment() {

    private var _binding: FragmentPrayerBinding? = null
    private val binding get() = _binding!!

    private lateinit var locationHelper: LocationHelper
    private lateinit var preferenceManager: PreferenceManager
    private lateinit var notificationHelper: AdhanNotificationHelper
    private lateinit var adapter: PrayerAdapter
    private var prayerList = mutableListOf<PrayerItem>()

    private var userLat = LocationHelper.DEFAULT_LAT
    private var userLng = LocationHelper.DEFAULT_LNG
    private var loadedLat: Double? = null
    private var loadedLng: Double? = null
    private var loadedIsCustom: Boolean? = null

    private var activeTimezone: TimeZone = TimeZone.getDefault()

    private val handler = Handler(Looper.getMainLooper())
    private val geocodeExecutor = Executors.newSingleThreadExecutor()
    private var countdownRunnable: Runnable? = null
    private var targetNextPrayerTimeMillis: Long = 0
    private var nextPrayerName: String = ""

    private val farduPrayers = setOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya")

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            permissions[Manifest.permission.POST_NOTIFICATIONS] == false
        ) {
            Toast.makeText(
                requireContext(),
                "Izin notifikasi dibutuhkan untuk suara Adzan",
                Toast.LENGTH_SHORT
            ).show()
        }
        detectLocationAndFetchPrayerTimes()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPrayerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        locationHelper = LocationHelper(requireContext())
        preferenceManager = PreferenceManager(requireContext())
        notificationHelper = AdhanNotificationHelper(requireContext())

        setupRecyclerView()

        binding.btnSettings.setOnClickListener {
            startActivity(android.content.Intent(requireContext(), com.example.muslimmajistir.ui.settings.SettingsActivity::class.java))
        }

        binding.pillLocation.setOnClickListener {
            if (locationHelper.isUsingCustomLocation()) {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Lokasi Dipindahkan")
                    .setMessage("Saat ini jadwal mengikuti lokasi pilihan Anda di peta.")
                    .setPositiveButton("Reset ke Lokasi GPS") { _, _ ->
                        locationHelper.clearCustomLocation()
                        Toast.makeText(requireContext(), "Kembali ke lokasi GPS...", Toast.LENGTH_SHORT).show()
                        detectLocationAndFetchPrayerTimes()
                    }
                    .setNegativeButton("Muat Ulang") { _, _ ->
                        detectLocationAndFetchPrayerTimes()
                    }
                    .show()
            } else {
                Toast.makeText(requireContext(), "Memperbarui lokasi...", Toast.LENGTH_SHORT).show()
                detectLocationAndFetchPrayerTimes()
            }
        }

        requestAppPermissions()
    }

    override fun onResume() {
        super.onResume()
        if (!::locationHelper.isInitialized) return

        // Jika pengguna baru memindahkan atau mereset lokasi di tab Peta, muat ulang jadwal otomatis
        val currentCustom = locationHelper.isUsingCustomLocation()
        val savedCoords = locationHelper.getSavedCustomCoordinates()
        val hasChanged = if (currentCustom && savedCoords != null) {
            loadedIsCustom != true || loadedLat != savedCoords.first || loadedLng != savedCoords.second
        } else {
            loadedIsCustom == true
        }

        if (hasChanged) {
            detectLocationAndFetchPrayerTimes()
        }
    }

    private fun requestAppPermissions() {
        showLoading(true)
        val permissionsToRequest = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        requestPermissionsLauncher.launch(permissionsToRequest.toTypedArray())
    }

    private fun detectLocationAndFetchPrayerTimes() {
        showLoading(true)
        binding.tvLocation.text = getString(R.string.detecting_location)

        locationHelper.getActiveLocation { lat, lng, isCustom, isGpsSuccess ->
            if (_binding == null) return@getActiveLocation
            userLat = lat
            userLng = lng
            loadedLat = lat
            loadedLng = lng
            loadedIsCustom = isCustom

            if (isCustom || isGpsSuccess) {
                val cachedName = if (isCustom) locationHelper.getSavedLocationName() else null
                if (!cachedName.isNullOrBlank()) {
                    binding.tvLocation.text = cachedName
                } else {
                    resolveAddressName(lat, lng, isCustom)
                }
            } else {
                binding.tvLocation.text = getString(R.string.default_location_bandung)
            }

            fetchRealPrayerTimes()
        }
    }

    private fun resolveAddressName(lat: Double, lng: Double, isCustom: Boolean) {
        val ctx = context ?: return
        val geocoder = Geocoder(ctx, Locale("id", "ID"))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(lat, lng, 1) { addresses ->
                if (_binding == null) return@getFromLocation
                val addressText = formatAddress(addresses.firstOrNull())
                if (isCustom) locationHelper.updateSavedLocationName(addressText)
                handler.post {
                    _binding?.tvLocation?.text = addressText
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
                        _binding?.tvLocation?.text = addressText
                    }
                } catch (e: Exception) {
                    handler.post {
                        _binding?.tvLocation?.text = if (isCustom) "Lokasi Terpilih" else "Lokasi Pengguna Aktif"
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
            else -> address.countryName ?: "Lokasi Pengguna Aktif"
        }
    }

    private fun showLoading(isLoading: Boolean) {
        _binding?.apply {
            progressBarPrayer.visibility = if (isLoading) View.VISIBLE else View.GONE
            rvPrayerTimes.visibility = if (isLoading) View.GONE else View.VISIBLE

            if (isLoading) {
                tvHijriDate.text = getString(R.string.loading_text)
                tvNextPrayerTime.text = "--:--"
                tvHeroCountdown.text = getString(R.string.loading_text)
                tvHeroSubtitle.text = getString(R.string.please_wait)
            }
        }
    }

    private fun setupRecyclerView() {
        adapter = PrayerAdapter(prayerList) { item, position ->
            showNotificationDialog(item, position)
        }
        binding.rvPrayerTimes.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@PrayerFragment.adapter
        }
    }

    private fun isFarduPrayer(name: String): Boolean {
        return name in farduPrayers
    }

    private fun getInitialMode(name: String): NotificationMode {
        val savedMode = preferenceManager.getNotificationMode(name)
        return if (!isFarduPrayer(name) && savedMode == NotificationMode.ADZAN) {
            NotificationMode.NOTIFICATION
        } else {
            savedMode
        }
    }

    // Menyesuaikan TimeZone dan label (WIB / WITA / WIT / GMT±X) berdasarkan koordinat lokasi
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

    private fun fetchRealPrayerTimes() {
        val (targetTz, _) = getTimezoneForCoordinates(userLat, userLng)
        activeTimezone = targetTz

        val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).apply {
            timeZone = targetTz
        }
        val todayStr = dateFormat.format(Date())

        // Memanggil API dengan method = 20 (Metode Standar Kemenag RI)
        ApiConfig.getApiService().getTimingsByCoordinates(todayStr, userLat, userLng, 20)
            .enqueue(object : Callback<AladhanTimingsResponse> {
                override fun onResponse(
                    call: Call<AladhanTimingsResponse>,
                    response: Response<AladhanTimingsResponse>
                ) {
                    if (_binding == null) return
                    showLoading(false)

                    if (response.isSuccessful && response.body() != null) {
                        val data = response.body()!!.data
                        val timings = data.timings
                        val hijri = data.date.hijri

                        binding.tvHijriDate.text = "${hijri.day} ${hijri.month.en} ${hijri.year} H"

                        val rawList = listOf(
                            PrayerItem("1", "Imsak", "Pre-Dawn", cleanTime(timings.imsak ?: "03:53"), android.R.drawable.ic_menu_today, notificationMode = getInitialMode("Imsak")),
                            PrayerItem("2", "Subuh", "Dawn", cleanTime(timings.fajr), android.R.drawable.ic_menu_today, notificationMode = getInitialMode("Subuh")),
                            PrayerItem("3", "Terbit", "Sunrise", cleanTime(timings.sunrise ?: "05:23"), android.R.drawable.ic_menu_day, notificationMode = getInitialMode("Terbit")),
                            PrayerItem("4", "Dzuhur", "Midday", cleanTime(timings.dhuhr), android.R.drawable.ic_menu_day, notificationMode = getInitialMode("Dzuhur")),
                            PrayerItem("5", "Ashar", "Afternoon", cleanTime(timings.asr), android.R.drawable.ic_menu_day, notificationMode = getInitialMode("Ashar")),
                            PrayerItem("6", "Maghrib", "Sunset", cleanTime(timings.maghrib), android.R.drawable.ic_menu_agenda, notificationMode = getInitialMode("Maghrib")),
                            PrayerItem("7", "Isya", "Night", cleanTime(timings.isha), android.R.drawable.ic_menu_recent_history, notificationMode = getInitialMode("Isya"))
                        )

                        determineNextPrayerAndUpdateUI(rawList)
                    } else {
                        binding.tvHijriDate.text = "-"
                        binding.tvHeroCountdown.text = "Gagal memuat"
                        binding.tvHeroSubtitle.text = "Tidak dapat mengambil jadwal sholat"
                        Toast.makeText(context, "Gagal memuat jadwal sholat", Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onFailure(call: Call<AladhanTimingsResponse>, t: Throwable) {
                    if (_binding == null) return
                    showLoading(false)
                    binding.tvHijriDate.text = "-"
                    binding.tvHeroCountdown.text = getString(R.string.offline_status)
                    binding.tvHeroSubtitle.text = getString(R.string.check_internet)
                    Toast.makeText(context, "Error koneksi", Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun cleanTime(rawTime: String): String {
        return rawTime.split(" ")[0]
    }

    private fun determineNextPrayerAndUpdateUI(rawList: List<PrayerItem>) {
        val (targetTz, tzLabel) = getTimezoneForCoordinates(userLat, userLng)
        activeTimezone = targetTz

        val now = Calendar.getInstance(targetTz)
        val currentMillis = now.timeInMillis
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        var foundNext = false

        val updatedList = rawList.map { item ->
            val prayerCal = Calendar.getInstance(targetTz)
            try {
                val parsedDate = timeFormat.parse(item.time)
                if (parsedDate != null) {
                    val tempCal = Calendar.getInstance().apply { time = parsedDate }
                    prayerCal.set(Calendar.HOUR_OF_DAY, tempCal.get(Calendar.HOUR_OF_DAY))
                    prayerCal.set(Calendar.MINUTE, tempCal.get(Calendar.MINUTE))
                    prayerCal.set(Calendar.SECOND, 0)
                    prayerCal.set(Calendar.MILLISECOND, 0)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            notificationHelper.schedulePrayerAlarm(item)

            if (!foundNext && prayerCal.timeInMillis > currentMillis) {
                foundNext = true
                targetNextPrayerTimeMillis = prayerCal.timeInMillis
                nextPrayerName = item.name
                item.copy(isActive = true, subtitle = "${item.subtitle} • Upcoming")
            } else {
                item.copy(isActive = false)
            }
        }.toMutableList()

        if (!foundNext) {
            val imsakItem = updatedList[0]
            val tempCal = Calendar.getInstance(targetTz).apply { add(Calendar.DAY_OF_YEAR, 1) }
            val parsedDate = timeFormat.parse(imsakItem.time)
            if (parsedDate != null) {
                val tCal = Calendar.getInstance().apply { time = parsedDate }
                tempCal.set(Calendar.HOUR_OF_DAY, tCal.get(Calendar.HOUR_OF_DAY))
                tempCal.set(Calendar.MINUTE, tCal.get(Calendar.MINUTE))
                tempCal.set(Calendar.SECOND, 0)
                tempCal.set(Calendar.MILLISECOND, 0)
            }
            targetNextPrayerTimeMillis = tempCal.timeInMillis
            nextPrayerName = imsakItem.name
            updatedList[0] = imsakItem.copy(isActive = true, subtitle = "Pre-Dawn • Tomorrow")
        }

        val activeItem = updatedList.firstOrNull { it.isActive } ?: updatedList[0]

        binding.tvNextPrayerTime.text = "${activeItem.time} $tzLabel"
        binding.tvHeroSubtitle.text = if (isFarduPrayer(activeItem.name)) {
            getString(R.string.hero_subtitle_prayer, activeItem.name)
        } else {
            getString(R.string.hero_subtitle_time, activeItem.name)
        }

        prayerList.clear()
        prayerList.addAll(updatedList)
        adapter.notifyDataSetChanged()

        startLiveCountdown()
    }

    private fun startLiveCountdown() {
        countdownRunnable?.let { handler.removeCallbacks(it) }

        countdownRunnable = object : Runnable {
            override fun run() {
                val currentMillis = Calendar.getInstance(activeTimezone).timeInMillis
                val diffMillis = targetNextPrayerTimeMillis - currentMillis

                if (diffMillis > 0) {
                    val totalSec = diffMillis / 1000
                    val hours = totalSec / 3600
                    val minutes = (totalSec % 3600) / 60
                    val seconds = totalSec % 60

                    _binding?.tvHeroCountdown?.text = getString(
                        R.string.countdown_format, nextPrayerName, hours, minutes, seconds
                    )
                    handler.postDelayed(this, 1000)
                } else {
                    showLoading(true)
                    fetchRealPrayerTimes()
                }
            }
        }
        handler.post(countdownRunnable!!)
    }

    private fun showNotificationDialog(item: PrayerItem, position: Int) {
        val availableModes = if (isFarduPrayer(item.name)) {
            NotificationMode.values().toList()
        } else {
            NotificationMode.values().filter { it != NotificationMode.ADZAN }
        }

        val options = availableModes.map { mode ->
            if (mode == NotificationMode.ADZAN && item.name == "Subuh") {
                "Suara Adzan"
            } else {
                mode.title
            }
        }.toTypedArray()

        val checkedItem = availableModes.indexOf(item.notificationMode).coerceAtLeast(0)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Atur Notifikasi ${item.name}")
            .setSingleChoiceItems(options, checkedItem) { dialog, which ->
                val selectedMode = availableModes[which]
                item.notificationMode = selectedMode

                preferenceManager.saveNotificationMode(item.name, selectedMode)
                notificationHelper.schedulePrayerAlarm(item)

                adapter.notifyItemChanged(position)
                Toast.makeText(
                    requireContext(),
                    "Notifikasi ${item.name}: ${options[which]}",
                    Toast.LENGTH_SHORT
                ).show()
                dialog.dismiss()
            }
            .setNegativeButton(getString(R.string.btn_cancel)) { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        countdownRunnable?.let { handler.removeCallbacks(it) }
        geocodeExecutor.shutdownNow()
        _binding = null
    }
}