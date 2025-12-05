package com.example.nutrizen.broadcast

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log

class AlHakmaService : Service() {
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("AlHakmaService", "تم بدء الخدمة")

        val sharedPref = getSharedPreferences("hakma_settings", Context.MODE_PRIVATE)
        val interval = sharedPref.getInt("notification_interval", 5)

        startNotifications(interval)
        Log.d("AlHakmaService", "تم ضبط المنبهات - الفترة: $interval دقيقة")

        return START_STICKY
    }

    private fun startNotifications(interval: Int) {
        val intent = Intent(this, AlHakmaReceiver::class.java)
        val requestCode = 12345
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val intervalInMillis = interval.toLong() * 60 * 1000
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        SystemClock.elapsedRealtime() + intervalInMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        SystemClock.elapsedRealtime() + intervalInMillis,
                        pendingIntent
                    )
                }
            } else {
                @Suppress("DEPRECATION")
                alarmManager.setInexactRepeating(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + intervalInMillis,
                    intervalInMillis,
                    pendingIntent
                )
            }
        } catch (e: Exception) {
            Log.e("AlHakmaService", "خطأ في جدولة الإشعارات: ${e.message}")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}