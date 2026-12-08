package com.example.muslimmajistir.model

import com.google.gson.annotations.SerializedName

data class AladhanTimingsResponse(
    @SerializedName("code") val code: Int,
    @SerializedName("status") val status: String,
    @SerializedName("data") val data: TimingsData
)

data class TimingsData(
    @SerializedName("timings") val timings: PrayerTimings,
    @SerializedName("date") val date: DateInfo
)