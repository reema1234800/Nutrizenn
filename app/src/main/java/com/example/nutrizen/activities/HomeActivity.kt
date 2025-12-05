package com.example.nutrizen.activities

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.nutrizen.NutrizenApp
import com.example.nutrizen.R
import com.example.nutrizen.adapters.RecipeAdapter
import com.example.nutrizen.models.Recipe
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.chip.Chip
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import com.google.firebase.auth.FirebaseAuth

class HomeActivity : AppCompatActivity() {

    private lateinit var recipesRecyclerView: RecyclerView
    private lateinit var recipeAdapter: RecipeAdapter
    private lateinit var bottomNavigation: BottomNavigationView

    private lateinit var chipBreakfast: Chip
    private lateinit var chipLunch: Chip
    private lateinit var chipDinner: Chip
    private lateinit var chipSnack: Chip
    private lateinit var pointsValue: TextView

    private var allRecipes = mutableListOf<Recipe>()
    private var filteredRecipes = mutableListOf<Recipe>()
    private var userHealthConditions = setOf<String>()
    private var currentSelectedChip: Chip? = null
    private var currentSelectedType: String? = null
    private var currentUserPoints = 0
    private var isDestroyed = false

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var recipesListener: ListenerRegistration? = null
    private var userListener: ListenerRegistration? = null
    private var recordedMealsListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            @Suppress("DEPRECATION")
            window.statusBarColor = getColor(R.color.beige)
        }

        WindowCompat.getInsetsController(window, window.decorView)?.isAppearanceLightStatusBars = true

        setContentView(R.layout.activity_home)

        try {
            com.google.android.gms.common.GooglePlayServicesUtil.isGooglePlayServicesAvailable(this)
        } catch (e: Exception) {
            Log.e("HomeActivity", "GMS: ${e.message}")
        }

        Log.d("HomeActivity", "Firebase Project: ${db.app.options.projectId}")

        initViews()
        loadPointsFromCache()
        setupRecyclerView()
        setupChips()
        setupBottomNavigation()
        loadRecordedMealsListener()
        loadRecipesDirectly()
    }

    private fun initViews() {
        try {
            recipesRecyclerView = findViewById(R.id.mealsRecyclerView)
            bottomNavigation = findViewById(R.id.bottomNavigation)
            chipBreakfast = findViewById(R.id.chipBreakfast)
            chipLunch = findViewById(R.id.chipLunch)
            chipDinner = findViewById(R.id.chipDinner)
            chipSnack = findViewById(R.id.chipSnack)
            pointsValue = findViewById(R.id.pointsValue)
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في تهيئة Views: ${e.message}")
        }
    }

    private fun loadPointsFromCache() {
        try {
            currentUserPoints = NutrizenApp.userPoints
            pointsValue.text = currentUserPoints.toString()
            Log.d("HomeActivity", "تم تحميل النقاط من Cache: $currentUserPoints")
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في تحميل النقاط من Cache: ${e.message}")
            pointsValue.text = "0"
        }
    }

    private fun setupRecyclerView() {
        try {
            recipeAdapter = RecipeAdapter { recipe ->
                if (!isDestroyed) {
                    val intent = Intent(this, RecipeActivity::class.java)
                    intent.putExtra("RECIPE_ID", recipe.id)
                    startActivity(intent)
                }
            }
            recipesRecyclerView.layoutManager = LinearLayoutManager(this)
            recipesRecyclerView.adapter = recipeAdapter
            recipesRecyclerView.setHasFixedSize(true)
            Log.d("HomeActivity", "RecyclerView setup done")
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في إعداد RecyclerView: ${e.message}")
        }
    }

    private fun setupChips() {
        try {
            chipBreakfast.setChipBackgroundColorResource(R.color.white)
            chipLunch.setChipBackgroundColorResource(R.color.white)
            chipDinner.setChipBackgroundColorResource(R.color.white)
            chipSnack.setChipBackgroundColorResource(R.color.white)

            chipBreakfast.setOnClickListener {
                if (!isDestroyed) handleChipClick(chipBreakfast, getString(R.string.meal_breakfast_value))
            }
            chipLunch.setOnClickListener {
                if (!isDestroyed) handleChipClick(chipLunch, getString(R.string.meal_lunch_value))
            }
            chipDinner.setOnClickListener {
                if (!isDestroyed) handleChipClick(chipDinner, getString(R.string.meal_dinner_value))
            }
            chipSnack.setOnClickListener {
                if (!isDestroyed) handleChipClick(chipSnack, getString(R.string.meal_snack_value))
            }
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في إعداد Chips: ${e.message}")
        }
    }

    private fun handleChipClick(chip: Chip, mealType: String) {
        try {
            if (currentSelectedChip == chip) {
                chip.isChecked = false
                chip.setChipBackgroundColorResource(R.color.white)
                currentSelectedChip = null
                currentSelectedType = null
                applyFilter()
            } else {
                currentSelectedChip?.isChecked = false
                currentSelectedChip?.setChipBackgroundColorResource(R.color.white)
                chip.isChecked = true
                chip.setChipBackgroundColorResource(R.color.beige)
                currentSelectedChip = chip
                currentSelectedType = mealType
                applyFilter()
            }
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في معالجة Chip: ${e.message}")
        }
    }

    private fun setupBottomNavigation() {
        try {
            bottomNavigation.selectedItemId = R.id.nav_home
            bottomNavigation.setOnItemSelectedListener { item ->
                if (isDestroyed) return@setOnItemSelectedListener false

                when (item.itemId) {
                    R.id.nav_home -> true
                    R.id.nav_ai -> {
                        startActivity(Intent(this, AiActivity::class.java))
                        true
                    }
                    R.id.nav_profile -> {
                        startActivity(Intent(this, ProfileActivity::class.java))
                        true
                    }
                    else -> false
                }
            }
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في إعداد Bottom Navigation: ${e.message}")
        }
    }

    private fun loadRecordedMealsListener() {
        try {
            val userId = auth.currentUser?.uid ?: return

            recordedMealsListener?.remove()
            recordedMealsListener = db.collection("recorded_meals")
                .whereEqualTo("userId", userId)
                .addSnapshotListener { snapshot, error ->
                    if (isDestroyed) return@addSnapshotListener

                    if (error != null) {
                        Log.e("HomeActivity", "خطأ في الاستماع لسجل الوجبات: ${error.message}")
                        return@addSnapshotListener
                    }

                    if (snapshot != null) {
                        updatePointsInBackground()
                    }
                }
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في loadRecordedMealsListener: ${e.message}")
        }
    }

    private fun updatePointsInBackground() {
        try {
            val user = auth.currentUser ?: return

            db.collection("recorded_meals")
                .whereEqualTo("userId", user.uid)
                .get()
                .addOnSuccessListener { snapshot ->
                    if (isDestroyed) return@addOnSuccessListener

                    val recordedMealsCount = snapshot.size()
                    val calculatedPoints = recordedMealsCount * 10

                    Log.d("HomeActivity", "عدد الوجبات المسجلة للمستخدم: $recordedMealsCount")
                    Log.d("HomeActivity", "النقاط المحسوبة: $calculatedPoints")

                    if (calculatedPoints != currentUserPoints) {
                        currentUserPoints = calculatedPoints
                        pointsValue.text = calculatedPoints.toString()
                        NutrizenApp.updateUserPoints(calculatedPoints)

                        db.collection("users").document(user.uid)
                            .update("points", calculatedPoints)
                            .addOnSuccessListener {
                                Log.d("HomeActivity", "تم تحديث النقاط بنجاح")
                            }
                            .addOnFailureListener { error ->
                                Log.e("HomeActivity", "خطأ في تحديث النقاط: ${error.message}")
                            }
                    }
                }
                .addOnFailureListener { error ->
                    Log.e("HomeActivity", "خطأ في جلب سجل الوجبات: ${error.message}")
                }
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في updatePointsInBackground: ${e.message}")
        }
    }

    private fun loadRecipesDirectly() {
        try {
            Log.d("HomeActivity", "تحميل الوصفات من Global Cache مباشرة")

            if (NutrizenApp.recipesCache.isNotEmpty()) {
                Log.d("HomeActivity", "وجدنا ${NutrizenApp.recipesCache.size} وصفة في الـ Cache")

                allRecipes.clear()
                allRecipes.addAll(NutrizenApp.recipesCache)

                Log.d("HomeActivity", "إجمالي الوصفات: ${allRecipes.size}")

                loadUserHealthConditions()
                applyFilter()
            } else {
                Log.d("HomeActivity", "Global Cache فارغ")
            }
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في loadRecipesDirectly: ${e.message}")
        }
    }

    private fun loadUserHealthConditions() {
        try {
            userHealthConditions = NutrizenApp.userHealthConditions.toSet()
            Log.d("HomeActivity", "الحالات الصحية المحملة من Cache: $userHealthConditions")

            userListener?.remove()
            userListener = db.collection("users").document(auth.currentUser?.uid ?: "")
                .addSnapshotListener { documentSnapshot, error ->
                    if (isDestroyed) return@addSnapshotListener

                    if (error != null) {
                        Log.e("HomeActivity", "خطأ في الاستماع لتحديثات الحالات الصحية: ${error.message}")
                        return@addSnapshotListener
                    }

                    if (documentSnapshot != null && documentSnapshot.exists()) {
                        val conditions = documentSnapshot.get("healthConditions") as? List<String> ?: emptyList()
                        if (conditions.toSet() != userHealthConditions) {
                            userHealthConditions = conditions.toSet()
                            NutrizenApp.updateUserHealthConditions(conditions)
                            Log.d("HomeActivity", "تم تحديث الحالات الصحية من Firestore: $userHealthConditions")
                            applyFilter()
                        }
                    }
                }
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في loadUserHealthConditions: ${e.message}")
        }
    }

    private fun applyFilter() {
        try {
            filteredRecipes.clear()

            val recipesToShow = if (userHealthConditions.isNotEmpty()) {
                allRecipes.filter { recipe ->
                    userHealthConditions.any { condition ->
                        recipe.suitable_condition.contains(condition, ignoreCase = true) ||
                                extractDiseaseCode(recipe.suitable_condition).contains(extractDiseaseCode(condition))
                    }
                }
            } else {
                allRecipes
            }

            if (currentSelectedType == null) {
                filteredRecipes.addAll(recipesToShow)
            } else {
                filteredRecipes.addAll(
                    recipesToShow.filter { it.meal_type == currentSelectedType }
                )
            }

            Log.d("HomeActivity", "تحديث الـ Adapter: ${filteredRecipes.size} عناصر")
            recipeAdapter.submitList(filteredRecipes.toList())
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في applyFilter: ${e.message}")
        }
    }

    private fun extractDiseaseCode(text: String): String {
        return text.split("(").getOrNull(0)?.trim() ?: text
    }

    override fun onDestroy() {
        super.onDestroy()
        isDestroyed = true
        recipesListener?.remove()
        userListener?.remove()
        recordedMealsListener?.remove()
        recipesRecyclerView.adapter = null
    }

    override fun onPause() {
        super.onPause()
        try {
            recipesListener?.remove()
            userListener?.remove()
            recordedMealsListener?.remove()
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في onPause: ${e.message}")
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            if (isDestroyed) return
            loadPointsFromCache()
            loadRecordedMealsListener()
            loadUserHealthConditions()
        } catch (e: Exception) {
            Log.e("HomeActivity", "خطأ في onResume: ${e.message}")
        }
    }
}