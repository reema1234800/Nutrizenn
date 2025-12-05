package com.example.nutrizen.broadcast

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.nutrizen.R
import com.google.firebase.firestore.FirebaseFirestore
import kotlin.random.Random

class AlHakmaReceiver : BroadcastReceiver() {

    companion object {
        private var mediaPlayer: MediaPlayer? = null
        private var soundStopHandler: Handler? = null
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return

        val db = FirebaseFirestore.getInstance()
        db.collection("notifications").limit(100).get()
            .addOnSuccessListener { querySnapshot ->
                if (!querySnapshot.isEmpty) {
                    val randomIndex = Random.nextInt(querySnapshot.documents.size)
                    val randomHakma = querySnapshot.documents[randomIndex]
                    val message = randomHakma.getString("Message") ?: "حكمة يومية"
                    showNotification(context, message)
                } else {
                    showNotification(context, "حكمة يومية")
                }
                scheduleNextNotification(context)
            }
            .addOnFailureListener {
                showNotification(context, "حكمة يومية")
                scheduleNextNotification(context)
            }
    }

    private fun showNotification(context: Context, message: String) {
        createNotificationChannel(context)

        val intent = Intent(context, com.example.nutrizen.activities.SettingsActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val pendingIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.getActivity(context, System.currentTimeMillis().toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        } else {
            @Suppress("DEPRECATION")
            PendingIntent.getActivity(context, System.currentTimeMillis().toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT)
        }

        val notificationId = System.currentTimeMillis().toInt()
        val notification = NotificationCompat.Builder(context, "hakma_channel_silent")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("حكمة اليوم")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVibrate(longArrayOf(500, 500, 500))
            .setLights(android.graphics.Color.YELLOW, 1000, 1000)
            .setAutoCancel(false)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(pendingIntent, true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSound(null)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)

        playAlarmSound(context)
    }

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                "hakma_channel_silent",
                "حكم يومية",
                android.app.NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "إشعارات الحكم والمقولات اليومية"
                enableVibration(true)
                vibrationPattern = longArrayOf(500, 500, 500)
                enableLights(true)
                lightColor = android.graphics.Color.YELLOW
                setSound(null, null)
                setBypassDnd(false)
            }

            val notificationManager = context.getSystemService(android.app.NotificationManager::class.java)
            notificationManager.deleteNotificationChannel("hakma_channel")
            notificationManager.deleteNotificationChannel("hakma_channel_silent")
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun playAlarmSound(context: Context) {
        stopAlarmSound()

        try {
            mediaPlayer = MediaPlayer()
            mediaPlayer?.apply {
                val soundResId = R.raw.notification_sound
                val afd = context.resources.openRawResourceFd(soundResId)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()

                setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                        .build()
                )
                isLooping = false
                prepare()
                start()
                Log.d("AlHakmaReceiver", "تم تشغيل الصوت المخصص")
            }

            if (soundStopHandler == null) {
                soundStopHandler = Handler(Looper.getMainLooper())
            }

            soundStopHandler?.postDelayed({
                stopAlarmSound()
            }, 3000)
        } catch (e: Exception) {
            Log.e("AlHakmaReceiver", "خطأ في تشغيل الصوت: ${e.message}")
        }
    }

    private fun stopAlarmSound() {
        try {
            soundStopHandler?.removeCallbacksAndMessages(null)
            soundStopHandler = null

            mediaPlayer?.apply {
                try {
                    if (isPlaying) {
                        stop()
                    }
                } catch (e: Exception) {
                    Log.e("AlHakmaReceiver", "خطأ في stop: ${e.message}")
                }
                try {
                    release()
                } catch (e: Exception) {
                    Log.e("AlHakmaReceiver", "خطأ في release: ${e.message}")
                }
            }
            mediaPlayer = null
            Log.d("AlHakmaReceiver", "تم إيقاف الصوت بنجاح")
        } catch (e: Exception) {
            Log.e("AlHakmaReceiver", "خطأ في إيقاف الصوت: ${e.message}")
        }
    }

    private fun scheduleNextNotification(context: Context) {
        val sharedPref = context.getSharedPreferences("hakma_settings", Context.MODE_PRIVATE)
        val interval = sharedPref.getInt("notification_interval", 5)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlHakmaReceiver::class.java)
        val requestCode = 12345
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val intervalInMillis = interval.toLong() * 60 * 1000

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
            Log.e("AlHakmaReceiver", "خطأ في جدولة الإشعار التالي: ${e.message}")
        }
    }
}