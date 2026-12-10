package com.example.muslimmajistir.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.muslimmajistir.ui.main.MainActivity
import com.example.muslimmajistir.R

class AdhanAudioService : Service() {

    private var mediaPlayer: MediaPlayer? = null

    companion object {
        const val CHANNEL_ID = "adhan_alarm_channel_v2"
        const val ACTION_STOP = "com.example.muslimmajistir.ACTION_STOP_ADHAN"
        const val NOTIFICATION_ID = 1001
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAdhanAndService()
            return START_NOT_STICKY
        }

        val prayerName = intent?.getStringExtra("PRAYER_NAME") ?: "Sholat"
        val prayerTime = intent?.getStringExtra("PRAYER_TIME") ?: ""
        val mode = intent?.getStringExtra("NOTIFICATION_MODE") ?: "ADZAN"

        createNotificationChannel()
        val notification = buildNotification(prayerName, prayerTime, mode)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        when (mode) {
            "ADZAN" -> playAdhanAudio(prayerName)
            "NOTIFICATION" -> playStandardNotificationSound()
        }

        return START_NOT_STICKY
    }

    private fun playAdhanAudio(prayerName: String) {
        stopMediaPlayer()

        // Pilih langsung file MP3 di res/raw/ berdasarkan waktu sholat
        val rawResId = if (prayerName.equals("Subuh", ignoreCase = true)) {
            R.raw.adzan_subuh
        } else {
            // Berlaku untuk Dzuhur, Ashar, Maghrib, dan Isya
            R.raw.adzan_fardu
        }

        try {
            val afd = resources.openRawResourceFd(rawResId)
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                isLooping = false
                setOnCompletionListener {
                    stopAdhanAndService()
                }
                prepare()
                start()
            }
            Log.d("ADZAN_DEBUG", "Berhasil memutar MP3 adzan untuk: $prayerName")
        } catch (e: Exception) {
            Log.e("ADZAN_DEBUG", "Gagal memutar MP3 adzan: ${e.message}", e)
            stopAdhanAndService()
        }
    }

    private fun playStandardNotificationSound() {
        stopMediaPlayer()
        val notifUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return
        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(applicationContext, notifUri)
                isLooping = false
                setOnCompletionListener { stopAdhanAndService() }
                prepare()
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            stopAdhanAndService()
        }
    }

    private fun buildNotification(prayerName: String, prayerTime: String, mode: String) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Waktu $prayerName Telah Tiba ($prayerTime)")
            .setContentText(
                if (mode == "ADZAN") "Suara adzan sedang berkumandang."
                else "Pengingat waktu $prayerName."
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .apply {
                if (mode == "ADZAN") {
                    addAction(
                        android.R.drawable.ic_media_pause,
                        "Matikan Adzan",
                        PendingIntent.getService(
                            this@AdhanAudioService,
                            1,
                            Intent(this@AdhanAudioService, AdhanAudioService::class.java).apply {
                                action = ACTION_STOP
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                }
            }
            .build()

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Alarm & Notifikasi Adzan",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi waktu sholat dan pemutar suara adzan"
                setSound(null, null)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun stopMediaPlayer() {
        mediaPlayer?.let {
            if (it.isPlaying) it.stop()
            it.release()
        }
        mediaPlayer = null
    }

    private fun stopAdhanAndService() {
        stopMediaPlayer()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        stopMediaPlayer()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}