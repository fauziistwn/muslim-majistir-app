package com.example.muslimmajistir.data.model

enum class NotificationMode(val title: String) {
    ALARM("Suara standar alarm"),
    NOTIFICATION("Suara standar notifikasi"),
    SILENT("Tanpa suara (notif saja)"),
    OFF("Nonaktif")
}

data class PrayerItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val time: String,
    val iconResId: Int,
    val isActive: Boolean = false,
    var notificationMode: NotificationMode = NotificationMode.NOTIFICATION
)