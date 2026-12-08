package com.example.muslimmajistir.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.muslimmajistir.data.model.NotificationMode

class PreferenceManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("muslim_majistir_prefs", Context.MODE_PRIVATE)

    fun saveNotificationMode(prayerName: String, mode: NotificationMode) {
        prefs.edit().putString("KEY_NOTIF_MODE_$prayerName", mode.name).apply()
    }

    fun getNotificationMode(prayerName: String): NotificationMode {
        val savedName = prefs.getString("KEY_NOTIF_MODE_$prayerName", NotificationMode.NOTIFICATION.name)
        return try {
            NotificationMode.valueOf(savedName ?: NotificationMode.NOTIFICATION.name)
        } catch (e: Exception) {
            NotificationMode.NOTIFICATION
        }
    }
}