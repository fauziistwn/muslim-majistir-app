package com.example.muslimmajistir.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.muslimmajistir.R
import com.example.muslimmajistir.data.model.NotificationMode

class AdhanBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prayerName = intent.getStringExtra("EXTRA_PRAYER_NAME") ?: "Sholat"
        val modeName = intent.getStringExtra("EXTRA_NOTIF_MODE") ?: NotificationMode.NOTIFICATION.name
        val mode = NotificationMode.valueOf(modeName)

        if (mode == NotificationMode.OFF) return

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channelId = "channel_adhan_service"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Jadwal Sholat & Adzan",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi Waktu Sholat Muslim Majistir"
                enableVibration(mode != NotificationMode.SILENT)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Waktu $prayerName Tiba")
            .setContentText("Saatnya menunaikan ibadah $prayerName untuk wilayah Anda.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        when (mode) {
            NotificationMode.ALARM, NotificationMode.NOTIFICATION -> {
                val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                builder.setSound(soundUri)
            }
            NotificationMode.SILENT -> {
                builder.setSound(null)
            }
            NotificationMode.OFF -> return
        }

        notificationManager.notify(prayerName.hashCode(), builder.build())
    }
}