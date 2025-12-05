package com.example.nutrizen.activities

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.app.ActivityCompat
import android.Manifest
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.example.nutrizen.NutrizenApp
import com.example.nutrizen.R
import com.example.nutrizen.models.Recipe
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.*

class SplashActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var job: Job? = null
    private var isDestroyed = false
    private var dataReady = false
    private val PERMISSION_REQUEST_CODE = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            @Suppress("DEPRECATION")
            window.statusBarColor = getColor(R.color.black)
        }
        WindowCompat.getInsetsController(window, window.decorView)?.isAppearanceLightStatusBars = false

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        requestPermissions()
    }

    private fun requestPermissions() {
        val permissionsNeeded = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.SCHEDULE_EXACT_ALARM)
                != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.SCHEDULE_EXACT_ALARM)
            }

            if (ContextCompat.checkSelfPermission(this, Manifest.permission.USE_EXACT_ALARM)
                != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.USE_EXACT_ALARM)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (ContextCompat.checkSelfPermission(this, "android.permission.READ_MEDIA_IMAGES")
                != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add("android.permission.READ_MEDIA_IMAGES")
            }
        }

        if (permissionsNeeded.isNotEmpty()) {
            ActivityCompat.requestPermissions(
                this,
                permissionsNeeded.toTypedArray(),
                PERMISSION_REQUEST_CODE
            )
        } else {
            startLoading()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            startLoading()
        }
    }

    private fun startLoading() {
        job = CoroutineScope(Dispatchers.Main).launch {
            try {
                if (NutrizenApp.isCacheLoaded && NutrizenApp.recipesCache.isNotEmpty()) {
                    Log.d("SplashActivity", "البيانات محملة بالفعل - الانتقال سريع")
                    navigateToNextScreen()
                } else {
                    Log.d("SplashActivity", "أول مرة أو كاش فارغ - بدء تحميل البيانات")
                    preloadAllData()

                    var waitCount = 0
                    while (!dataReady && waitCount < 600) {
                        delay(50)
                        waitCount++
                    }

                    Log.d("SplashActivity", "انتهاء الانتظار - dataReady: $dataReady")
                    if (!isDestroyed) {
                        navigateToNextScreen()
                    }
                }
            } catch (e: Exception) {
                Log.e("SplashActivity", "خطأ: ${e.message}")
                if (!isDestroyed) {
                    navigateToNextScreen()
                }
            }
        }
    }

    private fun preloadAllData() {
        val user = auth.currentUser

        if (user != null) {
            loadUserData(user.uid)
        }
        loadRecipesFromCache()
    }

    private fun loadUserData(userId: String) {
        try {
            db.collection("users").document(userId)
                .get(Source.CACHE)
                .addOnSuccessListener { cachedDoc ->
                    try {
                        if (cachedDoc.exists()) {
                            val conditions = cachedDoc.get("healthConditions") as? List<String> ?: emptyList()
                            NutrizenApp.updateUserHealthConditions(conditions)
                            Log.d("SplashActivity", "تم تحميل الحالات الصحية من الذاكرة: $conditions")
                        }
                    } catch (e: Exception) {
                        Log.e("SplashActivity", "خطأ في معالجة البيانات المخزنة: ${e.message}")
                    }
                }
                .addOnFailureListener { e ->
                    Log.d("SplashActivity", "لا توجد بيانات مخزنة: ${e.message}")
                }

            db.collection("users").document(userId)
                .get(Source.DEFAULT)
                .addOnSuccessListener { documents ->
                    try {
                        if (documents.exists()) {
                            val conditions = documents.get("healthConditions") as? List<String> ?: emptyList()
                            NutrizenApp.updateUserHealthConditions(conditions)
                            Log.d("SplashActivity", "تم تحميل الحالات الصحية: $conditions")
                        }
                    } catch (e: Exception) {
                        Log.e("SplashActivity", "خطأ في معالجة البيانات: ${e.message}")
                    }
                }
                .addOnFailureListener { e ->
                    Log.d("SplashActivity", "فشل جلب بيانات المستخدم: ${e.message}")
                }
        } catch (e: Exception) {
            Log.e("SplashActivity", "خطأ في loadUserData: ${e.message}")
        }
    }

    private fun loadRecipesFromCache() {
        try {
            db.collection("recipes")
                .get(Source.CACHE)
                .addOnSuccessListener { cachedDocs ->
                    try {
                        if (!cachedDocs.isEmpty) {
                            Log.d("SplashActivity", "من الذاكرة: ${cachedDocs.size()} وصفة")
                            parseRecipes(cachedDocs.documents)
                            NutrizenApp.isCacheLoaded = true
                            dataReady = true
                            if (!isDestroyed) {
                                navigateToNextScreen()
                            }
                            return@addOnSuccessListener
                        }
                        Log.d("SplashActivity", "الكاش فارغ - تحميل من الخادم")
                        loadRecipesFromServer()
                    } catch (e: Exception) {
                        Log.e("SplashActivity", "خطأ في معالجة البيانات المخزنة: ${e.message}")
                        loadRecipesFromServer()
                    }
                }
                .addOnFailureListener { e ->
                    Log.d("SplashActivity", "لا توجد بيانات مخزنة: ${e.message}")
                    loadRecipesFromServer()
                }
        } catch (e: Exception) {
            Log.e("SplashActivity", "خطأ في loadRecipesFromCache: ${e.message}")
            loadRecipesFromServer()
        }
    }

    private fun loadRecipesFromServer() {
        try {
            Log.d("SplashActivity", "بدء تحميل من الخادم...")
            db.collection("recipes")
                .get(Source.DEFAULT)
                .addOnSuccessListener { documents ->
                    try {
                        Log.d("SplashActivity", "تم الحصول على ${documents.size()} وصفة من الخادم")
                        parseRecipes(documents.documents)
                        NutrizenApp.isCacheLoaded = true
                        dataReady = true
                        Log.d("SplashActivity", "dataReady = true")
                        if (!isDestroyed) {
                            navigateToNextScreen()
                        }
                    } catch (e: Exception) {
                        Log.e("SplashActivity", "خطأ في معالجة البيانات: ${e.message}")
                        NutrizenApp.isCacheLoaded = true
                        dataReady = true
                        if (!isDestroyed) {
                            navigateToNextScreen()
                        }
                    }
                }
                .addOnFailureListener { e ->
                    Log.e("SplashActivity", "خطأ في الخادم: ${e.message}")
                    NutrizenApp.isCacheLoaded = true
                    dataReady = true
                    if (!isDestroyed) {
                        navigateToNextScreen()
                    }
                }
        } catch (e: Exception) {
            Log.e("SplashActivity", "خطأ في loadRecipesFromServer: ${e.message}")
            NutrizenApp.isCacheLoaded = true
            dataReady = true
            if (!isDestroyed) {
                navigateToNextScreen()
            }
        }
    }

    private fun parseRecipes(documents: List<com.google.firebase.firestore.DocumentSnapshot>) {
        try {
            val recipes = mutableListOf<Recipe>()
            documents.forEach { doc ->
                try {
                    val recipe = doc.toObject(Recipe::class.java)
                    if (recipe != null) {
                        recipes.add(recipe)
                        Log.d("SplashActivity", "تم تحليل: ${recipe.name}")
                    }
                } catch (e: Exception) {
                    Log.e("SplashActivity", "خطأ في التحليل: ${e.message}")
                }
            }

            NutrizenApp.recipesCache = recipes
            Log.d("SplashActivity", "تم حفظ ${recipes.size} وصفة في Global Cache")
        } catch (e: Exception) {
            Log.e("SplashActivity", "خطأ في parseRecipes: ${e.message}")
        }
    }

    private fun navigateToNextScreen() {
        try {
            val user = auth.currentUser
            val targetActivity = if (user != null) HomeActivity::class.java else WelcomeActivity::class.java

            Log.d("SplashActivity", "الانتقال إلى: ${targetActivity.simpleName}")
            startActivity(Intent(this, targetActivity).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
        } catch (e: Exception) {
            Log.e("SplashActivity", "خطأ في الانتقال: ${e.message}")
            finish()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isDestroyed = true
        job?.cancel()
    }
}