package com.example.muslimmajistir.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager

class AdhanBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prayerName = intent.getStringExtra("PRAYER_NAME") ?: "Sholat"
        val prayerTime = intent.getStringExtra("PRAYER_TIME") ?: ""
        val mode = intent.getStringExtra("NOTIFICATION_MODE") ?: "SOUND"

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "MuslimMajistir:AdhanWakeLock"
        )
        wakeLock.acquire(10_000L)

        val serviceIntent = Intent(context, AdhanAudioService::class.java).apply {
            putExtra("PRAYER_NAME", prayerName)
            putExtra("PRAYER_TIME", prayerTime)
            putExtra("NOTIFICATION_MODE", mode)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }
}