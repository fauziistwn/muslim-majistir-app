package com.example.muslimmajistir.ui.calendar

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.PopupWindow
import android.widget.TextView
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
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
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

    // 4. Dropdown pemilih Bulan & Tahun
    private var monthYearPopup: PopupWindow? = null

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
        setupMonthYearDropdownTrigger()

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

    private fun setupMonthYearDropdownTrigger() {
        val openDropdownListener = View.OnClickListener {
            showMonthYearDropdown(binding.tvGregorianMonthSubtitle)
        }

        binding.tvHijriMonthTitle.setOnClickListener(openDropdownListener)
        binding.tvGregorianMonthSubtitle.setOnClickListener(openDropdownListener)

        val titleParent = binding.tvHijriMonthTitle.parent as? ViewGroup
        if (titleParent != null && titleParent !== binding.root && titleParent !== binding.rvCalendarGrid.parent) {
            titleParent.setOnClickListener(openDropdownListener)
        }
    }

    private fun showMonthYearDropdown(anchorView: View) {
        val ctx = context ?: return
        if (monthYearPopup?.isShowing == true) {
            monthYearPopup?.dismiss()
            return
        }

        fun dp(value: Int): Int = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

        val surfaceColor = MaterialColors.getColor(ctx, com.google.android.material.R.attr.colorSurface, Color.WHITE)
        val onSurfaceColor = MaterialColors.getColor(ctx, com.google.android.material.R.attr.colorOnSurface, Color.BLACK)
        val primaryColor = MaterialColors.getColor(ctx, androidx.appcompat.R.attr.colorPrimary, Color.parseColor("#1B6B50"))
        val primaryContainerColor = MaterialColors.getColor(ctx, com.google.android.material.R.attr.colorPrimaryContainer, Color.parseColor("#D5F5E3"))
        val onPrimaryContainerColor = MaterialColors.getColor(ctx, com.google.android.material.R.attr.colorOnPrimaryContainer, Color.parseColor("#0B3B2B"))
        val outlineColor = MaterialColors.getColor(ctx, com.google.android.material.R.attr.colorOutlineVariant, Color.LTGRAY)

        var selectedMonth = currentMonth
        var selectedYear = currentYear

        val months = listOf(
            "Januari", "Februari", "Maret", "April",
            "Mei", "Juni", "Juli", "Agustus",
            "September", "Oktober", "November", "Desember"
        )
        val years = (1970..2100).toList()

        // Container utama dropdown
        val rootContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(surfaceColor)
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), outlineColor)
            }
        }

        // Header dropdown
        val tvHeader = TextView(ctx).apply {
            text = "Pilih Bulan & Tahun"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(onSurfaceColor)
            setPadding(dp(4), 0, dp(4), dp(10))
        }
        rootContainer.addView(tvHeader)

        // Baris 2 kolom (Bulan | Tahun)
        val columnsContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(210)
            )
        }

        lateinit var monthAdapter: ArrayAdapter<String>
        lateinit var yearAdapter: ArrayAdapter<Int>

        val monthListView = ListView(ctx).apply {
            divider = null
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.35f).apply {
                marginEnd = dp(6)
            }
        }

        val yearListView = ListView(ctx).apply {
            divider = null
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = dp(6)
            }
        }

        monthAdapter = object : ArrayAdapter<String>(ctx, android.R.layout.simple_list_item_1, months) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = (convertView as? TextView) ?: TextView(ctx).apply {
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                }
                val isSelected = (position + 1) == selectedMonth
                tv.text = months[position]
                if (isSelected) {
                    tv.setTypeface(null, Typeface.BOLD)
                    tv.setTextColor(onPrimaryContainerColor)
                    tv.background = GradientDrawable().apply {
                        setColor(primaryContainerColor)
                        cornerRadius = dp(10).toFloat()
                    }
                } else {
                    tv.setTypeface(null, Typeface.NORMAL)
                    tv.setTextColor(onSurfaceColor)
                    tv.background = null
                }
                return tv
            }
        }

        yearAdapter = object : ArrayAdapter<Int>(ctx, android.R.layout.simple_list_item_1, years) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = (convertView as? TextView) ?: TextView(ctx).apply {
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    gravity = Gravity.CENTER
                }
                val yearVal = years[position]
                val isSelected = yearVal == selectedYear
                tv.text = yearVal.toString()
                if (isSelected) {
                    tv.setTypeface(null, Typeface.BOLD)
                    tv.setTextColor(onPrimaryContainerColor)
                    tv.background = GradientDrawable().apply {
                        setColor(primaryContainerColor)
                        cornerRadius = dp(10).toFloat()
                    }
                } else {
                    tv.setTypeface(null, Typeface.NORMAL)
                    tv.setTextColor(onSurfaceColor)
                    tv.background = null
                }
                return tv
            }
        }

        monthListView.adapter = monthAdapter
        yearListView.adapter = yearAdapter

        monthListView.setOnItemClickListener { _, _, position, _ ->
            selectedMonth = position + 1
            monthAdapter.notifyDataSetChanged()
        }

        yearListView.setOnItemClickListener { _, _, position, _ ->
            selectedYear = years[position]
            yearAdapter.notifyDataSetChanged()
        }

        // Auto-scroll ke bulan dan tahun aktif
        monthListView.setSelection((selectedMonth - 2).coerceAtLeast(0))
        val activeYearIdx = years.indexOf(selectedYear).coerceAtLeast(0)
        yearListView.setSelection((activeYearIdx - 2).coerceAtLeast(0))

        // Garis pemisah vertikal tipis antara kolom Bulan dan Tahun
        val verticalDivider = View(ctx).apply {
            setBackgroundColor(outlineColor)
            layoutParams = LinearLayout.LayoutParams(dp(1), LinearLayout.LayoutParams.MATCH_PARENT)
        }

        columnsContainer.addView(monthListView)
        columnsContainer.addView(verticalDivider)
        columnsContainer.addView(yearListView)
        rootContainer.addView(columnsContainer)

        // Baris tombol aksi bawah (Hari Ini | Terapkan)
        val actionsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }

        val btnToday = TextView(ctx).apply {
            text = "Hari Ini"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(null, Typeface.BOLD)
            setTextColor(primaryColor)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            val outValue = TypedValue()
            ctx.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true)
            setBackgroundResource(outValue.resourceId)
            setOnClickListener {
                val now = Calendar.getInstance()
                currentYear = now.get(Calendar.YEAR)
                currentMonth = now.get(Calendar.MONTH) + 1
                monthYearPopup?.dismiss()
                loadCalendarForMonth(currentYear, currentMonth)
            }
        }

        val btnApply = MaterialButton(ctx).apply {
            text = "Terapkan"
            isAllCaps = false
            cornerRadius = dp(10)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(8)
            }
            setOnClickListener {
                currentMonth = selectedMonth
                currentYear = selectedYear
                monthYearPopup?.dismiss()
                loadCalendarForMonth(currentYear, currentMonth)
            }
        }

        actionsRow.addView(btnToday)
        actionsRow.addView(btnApply)
        rootContainer.addView(actionsRow)

        val popupWidth = (resources.displayMetrics.widthPixels - dp(48)).coerceIn(dp(260), dp(360))
        val popup = PopupWindow(
            rootContainer,
            popupWidth,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            elevation = dp(12).toFloat()
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
        }

        // Posisikan dropdown rata tengah di bawah judul bulan
        val xOffset = (anchorView.width - popupWidth) / 2
        popup.showAsDropDown(anchorView, xOffset, dp(8))
        monthYearPopup = popup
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
        binding.tvGregorianMonthSubtitle.text = "$gregorianMonthName $currentYear ▾"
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
        monthYearPopup?.dismiss()
        monthYearPopup = null
        activeCall?.cancel()
        _binding = null
    }
}