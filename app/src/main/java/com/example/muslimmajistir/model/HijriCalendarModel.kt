package com.example.muslimmajistir.data.model

data class CalendarDay(
    val hijriDay: Int?,
    val gregorianDay: Int?,
    val isToday: Boolean = false,
    val isEvent: Boolean = false
)

data class IslamicEvent(
    val dayNumber: String,
    val monthShort: String,
    val title: String,
    val dateGregorianStr: String,
    val badgeCategory: String
)

data class HijriMonthData(
    val hijriTitle: String,
    val gregorianSubtitle: String,
    val startOffset: Int,      // Jumlah sel kosong sebelum tanggal 1
    val totalDays: Int,        // Total hari dalam bulan Hijriah ini (29 atau 30)
    val gregStart: Int,        // Tanggal awal Masehi
    val gregDaysInPrev: Int,   // Jumlah hari di bulan Masehi sebelumnya (jika melewati pergantian bulan)
    val todayDay: Int?,        // Tanggal yang disorot sebagai "Hari Ini"
    val eventDays: List<Int>,  // Daftar tanggal yang memiliki peristiwa penting
    val islamicEvents: List<IslamicEvent>
)