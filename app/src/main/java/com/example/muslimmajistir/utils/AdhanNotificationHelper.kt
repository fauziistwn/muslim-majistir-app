package com.example.muslimmajistir.utils

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import com.example.muslimmajistir.data.model.PrayerItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AdhanNotificationHelper(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedulePrayerAlarm(item: PrayerItem) {
        val modeName = item.notificationMode.name.uppercase()

        if (modeName.contains("OFF") || modeName.contains("NONE") || modeName.contains("MATI")) {
            cancelPrayerAlarm(item)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!alarmManager.canScheduleExactAlarms()) {
                Toast.makeText(
                    context,
                    "Aktifkan izin 'Alarms & Reminders' agar adzan tepat waktu",
                    Toast.LENGTH_LONG
                ).show()
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                return
            }
        }

        val triggerMillis = calculateTriggerTimeMillis(item.time) ?: return
        val requestCode = item.name.hashCode()

        val intent = Intent(context, AdhanBroadcastReceiver::class.java).apply {
            putExtra("PRAYER_NAME", item.name)
            putExtra("PRAYER_TIME", item.time)
            putExtra("NOTIFICATION_MODE", modeName)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerMillis, pendingIntent)
        alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
    }

    fun cancelPrayerAlarm(item: PrayerItem) {
        val intent = Intent(context, AdhanBroadcastReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            item.name.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    private fun calculateTriggerTimeMillis(timeStr: String): Long? {
        return try {
            val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
            val parsed = sdf.parse(timeStr) ?: return null

            val parsedCal = Calendar.getInstance().apply { time = parsed }
            val now = Calendar.getInstance()

            val targetCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, parsedCal.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, parsedCal.get(Calendar.MINUTE))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (targetCal.timeInMillis <= now.timeInMillis) {
                targetCal.add(Calendar.DAY_OF_YEAR, 1)
            }

            targetCal.timeInMillis
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}