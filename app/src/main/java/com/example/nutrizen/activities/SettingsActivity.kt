package com.example.nutrizen.activities

import android.app.AlertDialog
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.nutrizen.NutrizenApp
import com.example.nutrizen.R
import com.example.nutrizen.broadcast.AlHakmaReceiver
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source

class SettingsActivity : AppCompatActivity() {

    private lateinit var etName: EditText
    private lateinit var etEmail: EditText
    private lateinit var etHealthConditions: EditText
    private lateinit var btnUpdate: Button
    private lateinit var etNotificationInterval: EditText
    private lateinit var btnTestNotification: Button
    private lateinit var btnSaveNotificationInterval: Button

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val selectedConditions = mutableListOf<String>()
    private val healthConditions = arrayOf(
        "GERD (الارتجاع المريئي)",
        "Gastritis (التهاب المعدة)",
        "IBS (القولون العصبي)",
        "Ulcerative Colitis (التهاب القولون التقرحي)",
        "Crohn’s Disease (مرض كرون)",
        "Celiac Disease (حساسية الغلوتين)",
        "Lactose Intolerance (عدم تحمّل اللاكتوز)",
        "Pancreatitis (التهاب البنكرياس)"
    )

    private var userListener: ListenerRegistration? = null

    private var mediaPlayer: MediaPlayer? = null
    private var soundStopHandler: Handler? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            @Suppress("DEPRECATION")
            window.statusBarColor = getColor(R.color.black)
        }

        WindowCompat.getInsetsController(window, window.decorView)?.isAppearanceLightStatusBars = false

        setContentView(R.layout.activity_settings)

        initViews()
        setupListeners()
        loadUserData()
        loadNotificationSettings()
        createNotificationChannel()
    }

    private fun initViews() {
        etName = findViewById(R.id.etName)
        etEmail = findViewById(R.id.etEmail)
        etHealthConditions = findViewById(R.id.etHealthConditions)
        btnUpdate = findViewById(R.id.btnUpdate)
        etNotificationInterval = findViewById(R.id.etNotificationInterval)
        btnTestNotification = findViewById(R.id.btnTestNotification)
        btnSaveNotificationInterval = findViewById(R.id.btnSaveNotificationInterval)
    }

    private fun setupListeners() {
        etHealthConditions.setOnClickListener {
            showHealthConditionsDialog()
        }

        btnUpdate.setOnClickListener {
            updateUserData()
        }

        btnSaveNotificationInterval.setOnClickListener {
            saveNotificationInterval()
        }

        btnTestNotification.setOnClickListener {
            testNotification()
        }

        try {
            val btnDeleteNotifications = findViewById<Button>(R.id.btnDeleteNotifications)
            btnDeleteNotifications?.setOnClickListener {
                deleteAllNotifications()
            }
        } catch (e: Exception) {
            Log.d("SettingsActivity", "زر حذف الإشعارات غير موجود في Layout")
        }

        setupBottomNavigation()
    }

    private fun setupBottomNavigation() {
        val bottomNavigation: com.google.android.material.bottomnavigation.BottomNavigationView =
            findViewById(R.id.bottomNavigation)
        bottomNavigation.selectedItemId = R.id.nav_profile
        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, HomeActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_ai -> {
                    startActivity(Intent(this, AiActivity::class.java))
                    true
                }
                R.id.nav_profile -> {
                    startActivity(Intent(this, ProfileActivity::class.java))
                    finish()
                    true
                }
                else -> false
            }
        }
    }

    private fun loadUserData() {
        val user = auth.currentUser ?: return

        db.collection("users").document(user.uid)
            .get(Source.CACHE)
            .addOnSuccessListener { document ->
                if (document != null) {
                    etName.setText(document.getString("name") ?: "")
                    etEmail.setText(user.email ?: "")
                    val conditions = document.get("healthConditions") as? List<*>
                    if (conditions != null) {
                        selectedConditions.clear()
                        selectedConditions.addAll(conditions.map { it.toString() })
                        updateHealthConditionsDisplay()
                    }
                    loadUserDataFromServer()
                } else {
                    loadUserDataFromServer()
                }
            }
    }

    private fun loadUserDataFromServer() {
        val user = auth.currentUser ?: return

        userListener = db.collection("users").document(user.uid)
            .addSnapshotListener { document, _ ->
                if (document != null && document.exists()) {
                    etName.setText(document.getString("name") ?: "")
                    etEmail.setText(user.email ?: "")
                    val conditions = document.get("healthConditions") as? List<*>
                    if (conditions != null) {
                        selectedConditions.clear()
                        selectedConditions.addAll(conditions.map { it.toString() })
                        updateHealthConditionsDisplay()
                    }
                }
            }
    }

    private fun loadNotificationSettings() {
        val sharedPref = getSharedPreferences("hakma_settings", Context.MODE_PRIVATE)
        val interval = sharedPref.getInt("notification_interval", 5)
        etNotificationInterval.setText(interval.toString())
    }

    private fun showHealthConditionsDialog() {
        val selectedItems = BooleanArray(healthConditions.size)

        // تعليم العناصر المختارة بالفعل
        for (i in healthConditions.indices) {
            selectedItems[i] = selectedConditions.contains(healthConditions[i])
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("اختر الحالات الصحية")
            .setMultiChoiceItems(
                healthConditions,
                selectedItems
            ) { _, which, isChecked ->
                if (isChecked) {
                    if (!selectedConditions.contains(healthConditions[which])) {
                        selectedConditions.add(healthConditions[which])
                    }
                } else {
                    selectedConditions.remove(healthConditions[which])
                }
            }
            .setPositiveButton("تأكيد") { _, _ ->
                updateHealthConditionsDisplay()
            }
            .setNegativeButton("إلغاء") { dialog, _ ->
                dialog.dismiss()
            }
            .create()

        dialog.show()
    }

    private fun updateHealthConditionsDisplay() {
        if (selectedConditions.isEmpty()) {
            etHealthConditions.setText("لم يتم تحديد حالات")
        } else {
            etHealthConditions.setText(selectedConditions.joinToString(", "))
        }
    }

    private fun updateUserData() {
        val user = auth.currentUser ?: return
        val name = etName.text.toString().trim()

        if (name.isEmpty()) {
            Toast.makeText(this, "الرجاء إدخال الاسم", Toast.LENGTH_SHORT).show()
            return
        }

        val userData = mapOf(
            "name" to name,
            "healthConditions" to selectedConditions
        )

        db.collection("users").document(user.uid)
            .update(userData)
            .addOnSuccessListener {
                Toast.makeText(this, "تم تحديث البيانات بنجاح", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "خطأ: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun saveNotificationInterval() {
        val intervalStr = etNotificationInterval.text.toString().trim()

        if (intervalStr.isEmpty()) {
            Toast.makeText(this, "الرجاء إدخال الفترة الزمنية", Toast.LENGTH_SHORT).show()
            return
        }

        val interval = intervalStr.toIntOrNull()

        if (interval == null || interval <= 0) {
            Toast.makeText(this, "الرجاء إدخال رقم صحيح أكبر من 0", Toast.LENGTH_SHORT).show()
            return
        }

        val sharedPref = getSharedPreferences("hakma_settings", Context.MODE_PRIVATE)
        sharedPref.edit().apply {
            putInt("notification_interval", interval)
            apply()
        }

        startNotifications(interval)
        Toast.makeText(this, "تم حفظ الفترة الزمنية بنجاح - $interval دقيقة", Toast.LENGTH_SHORT).show()
    }

    private fun testNotification() {
        db.collection("notifications").limit(100).get()
            .addOnSuccessListener { querySnapshot ->
                if (querySnapshot.isEmpty) {
                    showNotification("لا توجد حكم متاحة حالياً")
                    return@addOnSuccessListener
                }

                val randomIndex = kotlin.random.Random.nextInt(querySnapshot.documents.size)
                val randomHakma = querySnapshot.documents[randomIndex]
                val message = randomHakma.getString("Message") ?: "حكمة يومية"
                showNotification(message)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "خطأ في جلب الحكم: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showNotification(message: String) {
        createNotificationChannel()

        val intent = Intent(this, SettingsActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val pendingIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.getActivity(this, System.currentTimeMillis().toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        } else {
            @Suppress("DEPRECATION")
            PendingIntent.getActivity(this, System.currentTimeMillis().toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT)
        }

        val notificationId = System.currentTimeMillis().toInt()
        val notification = NotificationCompat.Builder(this, "hakma_channel_silent")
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

        NotificationManagerCompat.from(this).notify(notificationId, notification)

        playAlarmSound()
    }

    private fun createNotificationChannel() {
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

            val notificationManager = getSystemService(android.app.NotificationManager::class.java)
            notificationManager.deleteNotificationChannel("hakma_channel")
            notificationManager.deleteNotificationChannel("hakma_channel_silent")
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun playAlarmSound() {
        stopAlarmSound()

        try {
            mediaPlayer = MediaPlayer()
            mediaPlayer?.apply {
                val soundResId = R.raw.notification_sound
                val afd = resources.openRawResourceFd(soundResId)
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
                Log.d("SettingsActivity", "تم تشغيل الصوت المخصص")
            }

            if (soundStopHandler == null) {
                soundStopHandler = Handler(Looper.getMainLooper())
            }

            soundStopHandler?.postDelayed({
                stopAlarmSound()
            }, 3000)
        } catch (e: Exception) {
            Log.e("SettingsActivity", "خطأ في تشغيل الصوت: ${e.message}")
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
                    Log.e("SettingsActivity", "خطأ في stop: ${e.message}")
                }
                try {
                    release()
                } catch (e: Exception) {
                    Log.e("SettingsActivity", "خطأ في release: ${e.message}")
                }
            }
            mediaPlayer = null
            Log.d("SettingsActivity", "تم إيقاف الصوت بنجاح")
        } catch (e: Exception) {
            Log.e("SettingsActivity", "خطأ في إيقاف الصوت: ${e.message}")
        }
    }

    private fun deleteAllNotifications() {
        try {
            val notificationManager = getSystemService(android.app.NotificationManager::class.java)
            notificationManager.cancelAll()

            stopAlarmSound()

            Toast.makeText(this, "تم حذف جميع الإشعارات وإيقاف الصوت", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e("SettingsActivity", "خطأ في حذف الإشعارات: ${e.message}")
        }
    }

    private fun startNotifications(interval: Int) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, AlHakmaReceiver::class.java)
        val requestCode = 12345
        val pendingIntent = PendingIntent.getBroadcast(
            this,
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
            Log.e("SettingsActivity", "خطأ في بدء الإشعارات: ${e.message}")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopAlarmSound()
        userListener?.remove()
    }
}