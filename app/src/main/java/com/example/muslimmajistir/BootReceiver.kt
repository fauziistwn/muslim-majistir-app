package com.example.muslimmajistir.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.muslimmajistir.api.ApiConfig
import com.example.muslimmajistir.data.model.AladhanTimingsResponse
import com.example.muslimmajistir.data.model.NotificationMode
import com.example.muslimmajistir.data.model.PrayerItem
import com.example.muslimmajistir.data.preferences.PreferenceManager
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val validActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON"
        )
        if (intent.action !in validActions) return

        val pendingResult = goAsync()
        val locationHelper = LocationHelper(context)
        val preferenceManager = PreferenceManager(context)
        val notificationHelper = AdhanNotificationHelper(context)

        locationHelper.getActiveLocation { lat, lng, _, _ ->
            val todayStr = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

            ApiConfig.getApiService().getTimingsByCoordinates(todayStr, lat, lng, 20)
                .enqueue(object : Callback<AladhanTimingsResponse> {
                    override fun onResponse(
                        call: Call<AladhanTimingsResponse>,
                        response: Response<AladhanTimingsResponse>
                    ) {
                        try {
                            if (response.isSuccessful && response.body() != null) {
                                val timings = response.body()!!.data.timings
                                val farduSet = setOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya")

                                fun resolveMode(name: String): NotificationMode {
                                    val saved = preferenceManager.getNotificationMode(name)
                                    return if (name !in farduSet && saved == NotificationMode.ADZAN) {
                                        NotificationMode.NOTIFICATION
                                    } else {
                                        saved
                                    }
                                }

                                fun clean(raw: String): String = raw.split(" ")[0]

                                val items = listOf(
                                    PrayerItem("1", "Imsak", "Pre-Dawn", clean(timings.imsak ?: "04:00"), android.R.drawable.ic_menu_today, notificationMode = resolveMode("Imsak")),
                                    PrayerItem("2", "Subuh", "Dawn", clean(timings.fajr), android.R.drawable.ic_menu_today, notificationMode = resolveMode("Subuh")),
                                    PrayerItem("3", "Terbit", "Sunrise", clean(timings.sunrise ?: "05:30"), android.R.drawable.ic_menu_day, notificationMode = resolveMode("Terbit")),
                                    PrayerItem("4", "Dzuhur", "Midday", clean(timings.dhuhr), android.R.drawable.ic_menu_day, notificationMode = resolveMode("Dzuhur")),
                                    PrayerItem("5", "Ashar", "Afternoon", clean(timings.asr), android.R.drawable.ic_menu_day, notificationMode = resolveMode("Ashar")),
                                    PrayerItem("6", "Maghrib", "Sunset", clean(timings.maghrib), android.R.drawable.ic_menu_agenda, notificationMode = resolveMode("Maghrib")),
                                    PrayerItem("7", "Isya", "Night", clean(timings.isha), android.R.drawable.ic_menu_recent_history, notificationMode = resolveMode("Isya"))
                                )

                                items.forEach { notificationHelper.schedulePrayerAlarm(it) }
                            }
                        } finally {
                            pendingResult.finish()
                        }
                    }

                    override fun onFailure(call: Call<AladhanTimingsResponse>, t: Throwable) {
                        pendingResult.finish()
                    }
                })
        }
    }
}