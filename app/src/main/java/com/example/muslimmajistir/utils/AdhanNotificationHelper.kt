package com.example.muslimmajistir.utils

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import com.example.muslimmajistir.data.model.NotificationMode
import com.example.muslimmajistir.data.model.PrayerItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AdhanNotificationHelper(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun getRequestCode(item: PrayerItem): Int {
        return item.id.toIntOrNull() ?: item.name.hashCode()
    }

    fun schedulePrayerAlarm(item: PrayerItem) {
        if (item.notificationMode == NotificationMode.OFF) {
            cancelPrayerAlarm(item)
            return
        }

        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val parsedDate = try {
            timeFormat.parse(item.time)
        } catch (e: Exception) {
            null
        } ?: return

        val tempCal = Calendar.getInstance().apply { time = parsedDate }
        val triggerCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, tempCal.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, tempCal.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Jika jam sudah lewat hari ini, jadwalkan untuk besok
        if (triggerCal.timeInMillis <= System.currentTimeMillis()) {
            triggerCal.add(Calendar.DAY_OF_YEAR, 1)
        }

        val intent = Intent(context, AdhanBroadcastReceiver::class.java).apply {
            putExtra("PRAYER_NAME", item.name)
            putExtra("PRAYER_TIME", item.time)
            putExtra("NOTIFICATION_MODE", item.notificationMode.name)
            putExtra("NOTIFICATION_ID", 2000 + getRequestCode(item))
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            getRequestCode(item),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExact(triggerCal.timeInMillis, pendingIntent)
    }

    fun cancelPrayerAlarm(item: PrayerItem) {
        val intent = Intent(context, AdhanBroadcastReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            getRequestCode(item),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun testNotificationIn5Seconds(
        prayerName: String = "Dzuhur",
        mode: NotificationMode = NotificationMode.NOTIFICATION
    ) {
        val triggerMillis = System.currentTimeMillis() + 5_000L
        val intent = Intent(context, AdhanBroadcastReceiver::class.java).apply {
            putExtra("PRAYER_NAME", prayerName)
            putExtra("PRAYER_TIME", "Tes 5 Detik")
            putExtra("NOTIFICATION_MODE", mode.name)
            putExtra("NOTIFICATION_ID", 2999)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            9999,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExact(triggerMillis, pendingIntent)
        Toast.makeText(
            context,
            "Tes ${mode.title} ($prayerName) dalam 5 detik...",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun testAdhanIn5Seconds(prayerName: String = "Dzuhur") {
        testNotificationIn5Seconds(prayerName, NotificationMode.ADZAN)
    }

    private fun scheduleExact(triggerMillis: Long, pendingIntent: PendingIntent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
            return
        }

        val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerMillis, pendingIntent)
        alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
    }
}