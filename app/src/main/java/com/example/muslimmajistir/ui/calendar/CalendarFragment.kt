package com.example.muslimmajistir.ui.calendar

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.muslimmajistir.R
import com.example.muslimmajistir.api.ApiConfig
import com.example.muslimmajistir.data.model.CalendarDay
import com.example.muslimmajistir.data.model.IslamicEvent
import com.example.muslimmajistir.databinding.FragmentCalendarBinding
import com.example.muslimmajistir.model.AladhanCalendarResponse
import com.example.muslimmajistir.model.CalendarData
import com.example.muslimmajistir.ui.settings.SettingsActivity
import com.example.muslimmajistir.utils.LocationHelper
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.Calendar
import java.util.Locale

class CalendarFragment : Fragment() {

    private var _binding: FragmentCalendarBinding? = null
    private val binding get() = _binding!!

    private lateinit var locationHelper: LocationHelper
    private val calendar = Calendar.getInstance()
    private var currentYear = calendar.get(Calendar.YEAR)
    private var currentMonth = calendar.get(Calendar.MONTH) + 1

    private var userLat = LocationHelper.DEFAULT_LAT
    private var userLng = LocationHelper.DEFAULT_LNG
    private var loadedLat: Double? = null
    private var loadedLng: Double? = null
    private var loadedIsCustom: Boolean? = null

    // 1. Memory Cache agar saat pindah bulan tidak me-load internet terus menerus
    private val memoryCache = HashMap<String, List<CalendarData>>()

    // 2. Reference untuk membatalkan request API sebelumnya jika user pencet panah bertubi-tubi
    private var activeCall: Call<AladhanCalendarResponse>? = null

    // 3. Reuse Single Instance Adapters
    private lateinit var gridAdapter: CalendarDayAdapter
    private lateinit var eventsAdapter: IslamicEventAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCalendarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        locationHelper = LocationHelper(requireContext())
        setupRecyclerViews()

        binding.btnSettings.setOnClickListener {
            startActivity(Intent(requireContext(), SettingsActivity::class.java))
        }

        fetchActiveLocationAndLoadCalendar()

        binding.btnPrevMonth.setOnClickListener {
            if (currentMonth == 1) {
                currentMonth = 12
                currentYear--
            } else {
                currentMonth--
            }
            loadCalendarForMonth(currentYear, currentMonth)
        }

        binding.btnNextMonth.setOnClickListener {
            if (currentMonth == 12) {
                currentMonth = 1
                currentYear++
            } else {
                currentMonth++
            }
            loadCalendarForMonth(currentYear, currentMonth)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!::locationHelper.isInitialized || loadedIsCustom == null) return

        val currentCustom = locationHelper.isUsingCustomLocation()
        val savedCoords = locationHelper.getSavedCustomCoordinates()
        val hasChanged = if (currentCustom && savedCoords != null) {
            loadedIsCustom != true || loadedLat != savedCoords.first || loadedLng != savedCoords.second
        } else {
            loadedIsCustom == true
        }

        if (hasChanged) {
            fetchActiveLocationAndLoadCalendar()
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            onResume()
        }
    }

    private fun fetchActiveLocationAndLoadCalendar() {
        locationHelper.getActiveLocation { lat, lng, isCustom, _ ->
            if (!isAdded || _binding == null) return@getActiveLocation
            userLat = lat
            userLng = lng
            loadedLat = lat
            loadedLng = lng
            loadedIsCustom = isCustom
            loadCalendarForMonth(currentYear, currentMonth)
        }
    }

    private fun setupRecyclerViews() {
        gridAdapter = CalendarDayAdapter(emptyList()) { selectedDay ->
            selectedDay.hijriDay?.let { day ->
                context?.let {
                    Toast.makeText(
                        it,
                        getString(R.string.hijri_date_toast, day),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        binding.rvCalendarGrid.apply {
            layoutManager = GridLayoutManager(requireContext(), 7)
            adapter = gridAdapter
        }

        eventsAdapter = IslamicEventAdapter(emptyList())
        binding.rvIslamicEvents.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = eventsAdapter
        }
    }

    private fun loadCalendarForMonth(year: Int, month: Int) {
        val coordKey = String.format(Locale.US, "%.2f,%.2f", userLat, userLng)
        val cacheKey = "$year-$month-$coordKey"

        // Cek Cache memori terlebih dahulu
        if (memoryCache.containsKey(cacheKey)) {
            val cachedData = memoryCache[cacheKey]!!
            renderCalendarData(cachedData)
            return
        }

        // Jika tidak ada di cache, batalkan request lama yang masih jalan
        activeCall?.cancel()

        setLoadingState(true)

        activeCall = ApiConfig.getApiService().getCalendarByCoordinates(year, month, userLat, userLng)
        activeCall?.enqueue(object : Callback<AladhanCalendarResponse> {
            override fun onResponse(
                call: Call<AladhanCalendarResponse>,
                response: Response<AladhanCalendarResponse>
            ) {
                if (!isAdded || _binding == null) return
                setLoadingState(false)

                if (response.isSuccessful && response.body() != null) {
                    val dataList = response.body()!!.data
                    if (dataList.isNotEmpty()) {
                        memoryCache[cacheKey] = dataList
                        renderCalendarData(dataList)
                    }
                } else {
                    context?.let {
                        Toast.makeText(
                            it,
                            getString(R.string.calendar_fetch_error),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            override fun onFailure(call: Call<AladhanCalendarResponse>, t: Throwable) {
                if (call.isCanceled || !isAdded || _binding == null) return
                setLoadingState(false)
                context?.let {
                    Toast.makeText(
                        it,
                        getString(R.string.connection_error),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })
    }

    private fun renderCalendarData(dataList: List<CalendarData>) {
        if (dataList.isEmpty() || _binding == null) return

        val firstItem = dataList[0]
        val hijriMonthName = firstItem.date.hijri.month.en
        val hijriYear = firstItem.date.hijri.year
        val gregorianMonthName = firstItem.date.gregorian.month.en

        binding.tvHijriMonthTitle.text = "$hijriMonthName $hijriYear H"
        binding.tvGregorianMonthSubtitle.text = "$gregorianMonthName $currentYear"
        binding.tvEventSectionTag.text = "$hijriMonthName $hijriYear H"

        // Hitung sel kosong offset hari pertama (Aha = 0, Sen = 1, Sel = 2, dst)
        val cal = Calendar.getInstance()
        cal.set(currentYear, currentMonth - 1, 1)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val startOffset = dayOfWeek - 1

        val dayList = mutableListOf<CalendarDay>()

        for (i in 0 until startOffset) {
            dayList.add(CalendarDay(null, null))
        }

        val islamicEvents = mutableListOf<IslamicEvent>()

        val todayCalendar = Calendar.getInstance()
        val todayDay = todayCalendar.get(Calendar.DAY_OF_MONTH)
        val todayMonth = todayCalendar.get(Calendar.MONTH) + 1
        val todayYear = todayCalendar.get(Calendar.YEAR)

        val holidayBadge = getString(R.string.islamic_holiday_badge)

        dataList.forEach { item ->
            val gregDay = item.date.gregorian.day.toIntOrNull() ?: 1
            val hijriDay = item.date.hijri.day.toIntOrNull() ?: 1
            val holidays = item.date.hijri.holidays

            val isToday = (gregDay == todayDay && currentMonth == todayMonth && currentYear == todayYear)
            val isEvent = holidays.isNotEmpty()

            dayList.add(CalendarDay(hijriDay, gregDay, isToday, isEvent))

            holidays.forEach { holidayName ->
                islamicEvents.add(
                    IslamicEvent(
                        dayNumber = hijriDay.toString(),
                        monthShort = hijriMonthName.take(3),
                        title = holidayName,
                        dateGregorianStr = item.date.readable,
                        badgeCategory = holidayBadge
                    )
                )
            }
        }

        gridAdapter.updateData(dayList)
        eventsAdapter.updateData(islamicEvents)
    }

    private fun setLoadingState(isLoading: Boolean) {
        _binding?.let {
            it.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
            it.btnPrevMonth.isEnabled = !isLoading
            it.btnNextMonth.isEnabled = !isLoading
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        activeCall?.cancel()
        _binding = null
    }
}