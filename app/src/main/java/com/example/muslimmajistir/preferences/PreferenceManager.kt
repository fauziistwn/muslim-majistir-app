package com.example.muslimmajistir.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.muslimmajistir.data.model.NotificationMode

class PreferenceManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("muslim_majistir_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_LANGUAGE = "app_language"

        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        const val LANG_ID = "id"
        const val LANG_EN = "en"
    }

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

    fun saveThemeMode(mode: String) {
        prefs.edit().putString(KEY_THEME_MODE, mode).apply()
    }

    fun getThemeMode(): String {
        return prefs.getString(KEY_THEME_MODE, THEME_SYSTEM) ?: THEME_SYSTEM
    }

    fun saveLanguage(langCode: String) {
        prefs.edit().putString(KEY_LANGUAGE, langCode).apply()
    }

    fun getLanguage(): String {
        return prefs.getString(KEY_LANGUAGE, LANG_ID) ?: LANG_ID
    }
}