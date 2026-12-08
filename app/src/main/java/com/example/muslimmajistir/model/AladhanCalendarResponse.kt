package com.example.muslimmajistir.model

import com.google.gson.annotations.SerializedName

data class AladhanCalendarResponse(
    @SerializedName("code") val code: Int,
    @SerializedName("status") val status: String,
    @SerializedName("data") val data: List<CalendarData>
)

data class CalendarData(
    @SerializedName("timings") val timings: PrayerTimings?,
    @SerializedName("date") val date: DateInfo
)

data class PrayerTimings(
    @SerializedName("Imsak") val imsak: String? = null,
    @SerializedName("Fajr") val fajr: String,
    @SerializedName("Sunrise") val sunrise: String? = null,
    @SerializedName("Dhuhr") val dhuhr: String,
    @SerializedName("Asr") val asr: String,
    @SerializedName("Maghrib") val maghrib: String,
    @SerializedName("Isha") val isha: String
)

data class DateInfo(
    @SerializedName("readable") val readable: String,
    @SerializedName("gregorian") val gregorian: GregorianInfo,
    @SerializedName("hijri") val hijri: HijriInfo
)

data class GregorianInfo(
    @SerializedName("date") val date: String,
    @SerializedName("day") val day: String,
    @SerializedName("month") val month: MonthInfo,
    @SerializedName("year") val year: String
)

data class HijriInfo(
    @SerializedName("date") val date: String,
    @SerializedName("day") val day: String,
    @SerializedName("month") val month: MonthInfo,
    @SerializedName("year") val year: String,
    @SerializedName("holidays") val holidays: List<String> = emptyList()
)

data class MonthInfo(
    @SerializedName("number") val number: Int,
    @SerializedName("en") val en: String,
    @SerializedName("ar") val ar: String
)