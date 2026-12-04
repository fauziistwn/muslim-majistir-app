package com.example.muslimmajistir.ui.calendar

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.muslimmajistir.data.model.CalendarDay
import com.example.muslimmajistir.data.model.HijriMonthData
import com.example.muslimmajistir.data.model.IslamicEvent
import com.example.muslimmajistir.databinding.FragmentCalendarBinding

class CalendarFragment : Fragment() {

    private var _binding: FragmentCalendarBinding? = null
    private val binding get() = _binding!!

    private var currentMonthIndex = 1 // Default: Ramadan 1446 H
    private lateinit var monthsData: List<HijriMonthData>

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCalendarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initDummyData()
        renderCalendar()

        binding.btnPrevMonth.setOnClickListener {
            if (currentMonthIndex > 0) {
                currentMonthIndex--
                renderCalendar()
            }
        }

        binding.btnNextMonth.setOnClickListener {
            if (currentMonthIndex < monthsData.size - 1) {
                currentMonthIndex++
                renderCalendar()
            }
        }
    }

    private fun initDummyData() {
        monthsData = listOf(
            HijriMonthData(
                hijriTitle = "Sha'ban 1446 H",
                gregorianSubtitle = "January – February 2025",
                startOffset = 5,
                totalDays = 29,
                gregStart = 31,
                gregDaysInPrev = 31,
                todayDay = null,
                eventDays = listOf(15),
                islamicEvents = listOf(
                    IslamicEvent("15", "Sha", "Nisfu Sha'ban", "Thursday, 13 February 2025", "Amalan Sunnah")
                )
            ),
            HijriMonthData(
                hijriTitle = "Ramadan 1446 H",
                gregorianSubtitle = "March 2025",
                startOffset = 6,
                totalDays = 30,
                gregStart = 1,
                gregDaysInPrev = 28,
                todayDay = 12,
                eventDays = listOf(1, 17, 27),
                islamicEvents = listOf(
                    IslamicEvent("1", "Ram", "Awal Ramadan 1446 H", "Sabtu, 1 Maret 2025", "Puasa Wajib"),
                    IslamicEvent("17", "Ram", "Nuzulul Qur'an", "Senin, 17 Maret 2025", "Peringatan"),
                    IslamicEvent("27", "Ram", "Malam Lailatul Qadar", "Kamis, 27 Maret 2025", "10 Malam Akhir")
                )
            ),
            HijriMonthData(
                hijriTitle = "Shawwal 1446 H",
                gregorianSubtitle = "March – April 2025",
                startOffset = 1,
                totalDays = 29,
                gregStart = 31,
                gregDaysInPrev = 31,
                todayDay = null,
                eventDays = listOf(1),
                islamicEvents = listOf(
                    IslamicEvent("1", "Syaw", "Hari Raya Idul Fitri 1446 H", "Minggu, 30 Maret 2025", "Hari Raya")
                )
            )
        )
    }

    private fun renderCalendar() {
        val data = monthsData[currentMonthIndex]

        binding.tvHijriMonthTitle.text = data.hijriTitle
        binding.tvGregorianMonthSubtitle.text = data.gregorianSubtitle
        binding.tvEventSectionTag.text = data.hijriTitle

        // 1. Generate List Sel Hari (termasuk offset kosong di awal)
        val dayList = mutableListOf<CalendarDay>()

        // Offset kosong
        for (i in 0 until data.startOffset) {
            dayList.add(CalendarDay(null, null))
        }

        // Tanggal 1 sampai total hari dalam bulan
        for (d in 1..data.totalDays) {
            var gregDate = data.gregStart + (d - 1)
            if (gregDate > data.gregDaysInPrev && data.gregStart > 20) {
                gregDate -= data.gregDaysInPrev
            }

            val isToday = (d == data.todayDay)
            val isEvent = data.eventDays.contains(d)

            dayList.add(CalendarDay(d, gregDate, isToday, isEvent))
        }

        // 2. Setup RecyclerView Grid 7 Kolom
        val gridAdapter = CalendarDayAdapter(dayList) { selectedDay ->
            selectedDay.hijriDay?.let { day ->
                Toast.makeText(requireContext(), "Tanggal: $day ${data.hijriTitle}", Toast.LENGTH_SHORT).show()
            }
        }

        binding.rvCalendarGrid.apply {
            layoutManager = GridLayoutManager(requireContext(), 7)
            adapter = gridAdapter
        }

        // 3. Setup RecyclerView Peristiwa Islam
        val eventsAdapter = IslamicEventAdapter(data.islamicEvents)
        binding.rvIslamicEvents.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = eventsAdapter
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}