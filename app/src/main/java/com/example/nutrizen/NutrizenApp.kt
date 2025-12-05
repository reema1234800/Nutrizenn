package com.example.nutrizen

import android.app.Application
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import com.example.nutrizen.models.Recipe
import com.example.nutrizen.broadcast.AlHakmaService
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.firestoreSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NutrizenApp : Application() {
    companion object {
        var recipesCache: List<Recipe> = emptyList()
        var isCacheLoaded = false
        var userHealthConditions: List<String> = emptyList()
        var userPoints: Int = 0

        fun clearCache() {
            recipesCache = emptyList()
            isCacheLoaded = false
        }

        fun updateUserHealthConditions(conditions: List<String>) {
            userHealthConditions = conditions
            Log.d("NutrizenApp", "تم تحديث الحالات الصحية: $conditions")
        }

        fun clearUserHealthConditions() {
            userHealthConditions = emptyList()
        }

        fun updateUserPoints(points: Int) {
            userPoints = points
            Log.d("NutrizenApp", "تم تحديث النقاط: $points")
        }
    }

    override fun onCreate() {
        super.onCreate()

        try {
            FirebaseFirestore.getInstance().firestoreSettings = firestoreSettings {
                isPersistenceEnabled = true
                cacheSizeBytes = FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED
            }
            Log.d("NutrizenApp", "تم تهيئة Firestore بنجاح")
        } catch (e: Exception) {
            Log.e("NutrizenApp", "خطأ في تهيئة Firestore: ${e.message}")
        }

        CoroutineScope(Dispatchers.Main).launch {
            try {
                initializeNotificationService()
            } catch (e: Exception) {
                Log.e("NutrizenApp", "خطأ في تهيئة خدمة الإشعارات: ${e.message}")
            }
        }
    }

    private fun initializeNotificationService() {
        try {
            val sharedPref: SharedPreferences = getSharedPreferences("hakma_settings", MODE_PRIVATE)
            val interval = sharedPref.getInt("notification_interval", 5)

            val serviceIntent = Intent(this, AlHakmaService::class.java)
            serviceIntent.putExtra("interval", interval)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                @Suppress("DEPRECATION")
                startService(serviceIntent)
            }
            Log.d("NutrizenApp", "تم بدء خدمة الإشعارات بنجاح")
        } catch (e: Exception) {
            Log.e("NutrizenApp", "خطأ في تهيئة خدمة الإشعارات: ${e.message}")
        }
    }
}