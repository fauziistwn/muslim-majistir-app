package com.example.muslimmajistir.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.muslimmajistir.ui.main.MainActivity
import com.example.muslimmajistir.data.model.NotificationMode

class AdhanBroadcastReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_STANDARD_ID = "prayer_standard_notif_channel_v1"
        const val CHANNEL_SILENT_ID = "prayer_silent_notif_channel_v1"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val prayerName = intent.getStringExtra("PRAYER_NAME") ?: "Sholat"
        val prayerTime = intent.getStringExtra("PRAYER_TIME") ?: ""
        val modeName = intent.getStringExtra("NOTIFICATION_MODE") ?: NotificationMode.ADZAN.name
        val notificationId = intent.getIntExtra("NOTIFICATION_ID", prayerName.hashCode())

        when (modeName) {
            NotificationMode.OFF.name -> return

            NotificationMode.ADZAN.name -> {
                val serviceIntent = Intent(context, AdhanAudioService::class.java).apply {
                    putExtra("PRAYER_NAME", prayerName)
                    putExtra("PRAYER_TIME", prayerTime)
                    putExtra("NOTIFICATION_MODE", modeName)
                }
                ContextCompat.startForegroundService(context, serviceIntent)
            }

            NotificationMode.NOTIFICATION.name -> {
                showStandardOrSilentNotification(
                    context = context,
                    prayerName = prayerName,
                    prayerTime = prayerTime,
                    notificationId = notificationId,
                    isSilent = false
                )
            }

            NotificationMode.SILENT.name -> {
                showStandardOrSilentNotification(
                    context = context,
                    prayerName = prayerName,
                    prayerTime = prayerTime,
                    notificationId = notificationId,
                    isSilent = true
                )
            }
        }
    }

    private fun showStandardOrSilentNotification(
        context: Context,
        prayerName: String,
        prayerTime: String,
        notificationId: Int,
        isSilent: Boolean
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = if (isSilent) CHANNEL_SILENT_ID else CHANNEL_STANDARD_ID

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = if (isSilent) {
                NotificationChannel(
                    CHANNEL_SILENT_ID,
                    "Pengingat Sholat (Tanpa Suara)",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifikasi pengingat waktu sholat tanpa suara"
                    setSound(null, null)
                    enableVibration(false)
                }
            } else {
                val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()

                NotificationChannel(
                    CHANNEL_STANDARD_ID,
                    "Pengingat Sholat (Suara Notifikasi)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi pengingat waktu sholat dengan nada standar HP"
                    setSound(defaultSoundUri, audioAttributes)
                    enableVibration(true)
                }
            }
            manager.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            notificationId,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Waktu $prayerName Telah Tiba ($prayerTime)")
            .setContentText("Saatnya menunaikan ibadah / persiapan waktu $prayerName.")
            .setPriority(if (isSilent) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)

        if (!isSilent) {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            builder.setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
        } else {
            builder.setSilent(true)
        }

        manager.notify(notificationId, builder.build())
    }
}