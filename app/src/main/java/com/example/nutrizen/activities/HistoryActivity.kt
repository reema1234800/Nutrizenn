package com.example.nutrizen.activities

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.nutrizen.R
import com.example.nutrizen.adapters.HistoryMealAdapter
import com.example.nutrizen.models.RecordedMeal
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import com.google.firebase.auth.FirebaseAuth
import android.util.Log

class HistoryActivity : AppCompatActivity() {

    private lateinit var historyRecyclerView: RecyclerView
    private lateinit var historyAdapter: HistoryMealAdapter
    private lateinit var bottomNavigation: BottomNavigationView

    private var allRecordedMeals = mutableListOf<RecordedMeal>()

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var mealsListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)

        initViews()
        setupRecyclerView()
        setupBottomNavigation()
        loadRecordedMeals()
    }

    private fun initViews() {
        historyRecyclerView = findViewById(R.id.historyRecyclerView)
        bottomNavigation = findViewById(R.id.bottomNavigation)
    }

    private fun setupRecyclerView() {
        historyAdapter = HistoryMealAdapter(allRecordedMeals as List<RecordedMeal>,
            { recordedMeal ->
                val intent = Intent(this, RateMealActivity::class.java)
                intent.putExtra("RECORDED_MEAL_ID", recordedMeal.id)
                intent.putExtra("MEAL_NAME", recordedMeal.name)
                startActivity(intent)
            },
            { recordedMeal ->
                deleteMeal(recordedMeal)
            }
        )
        historyRecyclerView.layoutManager = LinearLayoutManager(this)
        historyRecyclerView.adapter = historyAdapter
    }

    private fun deleteMeal(recordedMeal: RecordedMeal) {
        val builder = android.app.AlertDialog.Builder(this)
        builder.setTitle("حذف الوجبة")
        builder.setMessage("هل تريد حذف هذه الوجبة من السجل؟")
        builder.setPositiveButton("نعم") { _, _ ->
            db.collection("recorded_meals").document(recordedMeal.id)
                .delete()
                .addOnSuccessListener {
                    Toast.makeText(this, "✓ تم حذف الوجبة بنجاح", Toast.LENGTH_SHORT).show()
                    Log.d("HistoryActivity", "تم حذف الوجبة: ${recordedMeal.id}")
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "خطأ: فشل حذف الوجبة", Toast.LENGTH_SHORT).show()
                    Log.e("HistoryActivity", "خطأ في حذف الوجبة: ${e.message}")
                }
        }
        builder.setNegativeButton("إلغاء") { dialog, _ ->
            dialog.dismiss()
        }
        builder.show()
    }

    private fun setupBottomNavigation() {
        bottomNavigation.selectedItemId = R.id.nav_home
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

    private fun loadRecordedMeals() {
        Log.d("HistoryActivity", "بدء تحميل الوجبات المسجلة")

        val userId = auth.currentUser?.uid
        if (userId == null) {
            Log.e("HistoryActivity", "لم يتم تسجيل الدخول")
            Toast.makeText(this, "يرجى تسجيل الدخول أولاً", Toast.LENGTH_SHORT).show()
            return
        }

        Log.d("HistoryActivity", "تحميل الوجبات للمستخدم: $userId")

        db.collection("recorded_meals")
            .whereEqualTo("userId", userId)
            .get(Source.CACHE)
            .addOnSuccessListener { cachedSnapshot ->
                Log.d("HistoryActivity", "عدد الوجبات من الذاكرة: ${cachedSnapshot.size()}")
                if (!cachedSnapshot.isEmpty) {
                    processMealsSnapshot(cachedSnapshot.documents)
                }
            }
            .addOnFailureListener { exception ->
                Log.e("HistoryActivity", "خطأ في جلب البيانات من الذاكرة: ${exception.message}")
            }

        mealsListener?.remove()
        mealsListener = db.collection("recorded_meals")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("HistoryActivity", "خطأ في الاستماع: ${error.message}")
                    Toast.makeText(this, "خطأ في تحميل الوجبات", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    Log.d("HistoryActivity", "عدد الوجبات من الخادم: ${snapshot.size()}")
                    processMealsSnapshot(snapshot.documents)
                } else {
                    Log.d("HistoryActivity", "لم يتم استقبال بيانات")
                }
            }
    }

    private fun processMealsSnapshot(documents: List<com.google.firebase.firestore.DocumentSnapshot>) {
        Log.d("HistoryActivity", "معالجة ${documents.size} وثيقة")

        allRecordedMeals.clear()

        for (document in documents) {
            try {
                Log.d("HistoryActivity", "معالجة الوثيقة: ${document.id}")

                val recordedAt = (document.get("recordedAt") as? Number)?.toLong() ?: System.currentTimeMillis()

                val name = document.getString("recipeName")
                    ?: document.getString("mealName")
                    ?: "وجبة"

                val image = document.getString("image")
                    ?: document.getString("imageBase64")
                    ?: ""

                val calories = (document.get("calories") as? Number)?.toInt() ?: 0
                val protein = (document.get("protein") as? Number)?.toInt() ?: 0
                val carbs = (document.get("carbs") as? Number)?.toInt() ?: 0
                val fats = (document.get("fats") as? Number)?.toInt() ?: 0

                Log.d("HistoryActivity", "الوجبة: $name - السعرات: $calories")

                val recordedMeal = RecordedMeal(
                    id = document.id,
                    name = name,
                    mealType = "",
                    calories = calories,
                    protein = protein,
                    carbs = carbs,
                    fats = fats,
                    image = image,
                    recordedAt = recordedAt
                )
                allRecordedMeals.add(recordedMeal)
            } catch (e: Exception) {
                Log.e("HistoryActivity", "خطأ في معالجة الوجبة: ${e.message}", e)
            }
        }

        Log.d("HistoryActivity", "إجمالي الوجبات المضافة: ${allRecordedMeals.size}")

        allRecordedMeals.sortByDescending { it.recordedAt }
        historyAdapter.updateMeals(allRecordedMeals)
    }

    override fun onDestroy() {
        super.onDestroy()
        mealsListener?.remove()
    }
}