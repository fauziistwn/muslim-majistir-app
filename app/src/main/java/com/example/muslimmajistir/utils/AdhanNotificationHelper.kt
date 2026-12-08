package com.example.muslimmajistir.utils

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.muslimmajistir.data.model.NotificationMode
import com.example.muslimmajistir.data.model.PrayerItem
import com.example.muslimmajistir.receiver.AdhanBroadcastReceiver
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AdhanNotificationHelper(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    @SuppressLint("ScheduleExactAlarm")
    fun schedulePrayerAlarm(prayerItem: PrayerItem) {
        if (prayerItem.notificationMode == NotificationMode.OFF) return

        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val parsedDate = try { timeFormat.parse(prayerItem.time) } catch (e: Exception) { null } ?: return

        val calendar = Calendar.getInstance().apply {
            val temp = Calendar.getInstance().apply { time = parsedDate }
            set(Calendar.HOUR_OF_DAY, temp.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, temp.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Jika waktu sholat hari ini sudah lewat, jadwalkan untuk esok hari
        if (calendar.timeInMillis <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        val intent = Intent(context, AdhanBroadcastReceiver::class.java).apply {
            putExtra("EXTRA_PRAYER_NAME", prayerItem.name)
            putExtra("EXTRA_NOTIF_MODE", prayerItem.notificationMode.name)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            prayerItem.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                pendingIntent
            )
        } else {
            alarmManager.setExact(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                pendingIntent
            )
        }
    }
}