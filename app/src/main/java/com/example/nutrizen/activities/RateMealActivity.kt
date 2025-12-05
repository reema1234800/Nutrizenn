package com.example.nutrizen.activities

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.nutrizen.R
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.auth.FirebaseAuth

class RateMealActivity : AppCompatActivity() {

    private lateinit var mealImage: ImageView
    private lateinit var mealName: TextView

    private lateinit var cbSymptom1: CheckBox
    private lateinit var cbSymptom2: CheckBox
    private lateinit var cbSymptom3: CheckBox
    private lateinit var cbSymptom4: CheckBox
    private lateinit var cbSymptom5: CheckBox
    private lateinit var cbSymptom6: CheckBox

    private lateinit var etNotes: EditText
    private lateinit var btnSaveRating: Button
    private lateinit var btnDeleteMeal: Button
    private lateinit var btnAddFavorite: ImageView
    private lateinit var bottomNavigation: BottomNavigationView

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var recordedMealId = ""
    private var mealImageBase64 = ""
    private var currentRating = 0
    private var isSaving = false
    private var recipeId = ""
    private var isFavorite = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_rate_meal)

            initViews()
            setupButtons()
            setupBottomNavigation()
            loadMealData()
        } catch (e: Exception) {
            Log.e("RateMealActivity", "خطأ في onCreate: ${e.message}")
            Toast.makeText(this, "خطأ: ${e.message}", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun initViews() {
        try {
            mealImage = findViewById(R.id.mealImage) ?: throw Exception("mealImage not found")
            mealName = findViewById(R.id.mealName) ?: throw Exception("mealName not found")

            cbSymptom1 = findViewById(R.id.cbSymptom1) ?: throw Exception("cbSymptom1 not found")
            cbSymptom2 = findViewById(R.id.cbSymptom2) ?: throw Exception("cbSymptom2 not found")
            cbSymptom3 = findViewById(R.id.cbSymptom3) ?: throw Exception("cbSymptom3 not found")
            cbSymptom4 = findViewById(R.id.cbSymptom4) ?: throw Exception("cbSymptom4 not found")
            cbSymptom5 = findViewById(R.id.cbSymptom5) ?: throw Exception("cbSymptom5 not found")
            cbSymptom6 = findViewById(R.id.cbSymptom6) ?: throw Exception("cbSymptom6 not found")

            etNotes = findViewById(R.id.etNotes) ?: throw Exception("etNotes not found")
            btnSaveRating = findViewById(R.id.btnSaveRating) ?: throw Exception("btnSaveRating not found")
            btnDeleteMeal = findViewById(R.id.btnDeleteMeal) ?: throw Exception("btnDeleteMeal not found")
            btnAddFavorite = findViewById(R.id.btnAddFavorite) ?: throw Exception("btnAddFavorite not found")
            bottomNavigation = findViewById(R.id.bottomNavigation) ?: throw Exception("bottomNavigation not found")
        } catch (e: Exception) {
            Log.e("RateMealActivity", "خطأ في initViews: ${e.message}")
            throw e
        }
    }

    private fun loadMealData() {
        recordedMealId = intent.getStringExtra("RECORDED_MEAL_ID") ?: run {
            finish()
            return
        }

        val name = intent.getStringExtra("MEAL_NAME") ?: "وجبة"
        mealImageBase64 = intent.getStringExtra("MEAL_IMAGE") ?: ""
        recipeId = intent.getStringExtra("RECIPE_ID") ?: ""

        mealName.text = name

        if (mealImageBase64.isNotEmpty()) {
            displayImage(mealImageBase64)
        } else {
            loadMealImageFromFirestore()
        }

        window.decorView.post {
            loadHealthCompatibilityNotes()
        }

        checkIfFavorite()
    }

    private fun loadHealthCompatibilityNotes() {
        try {
            db.collection("recorded_meals").document(recordedMealId)
                .get()
                .addOnSuccessListener { document ->
                    if (document.exists() && !isDestroyed && !isFinishing) {
                        val notes = document.getString("notes") ?: ""
                        if (notes.isNotEmpty() && !isDestroyed && !isFinishing) {
                            etNotes.setText(notes)
                            Log.d("RateMealActivity", "تم تحميل الملاحظات: $notes")
                        }
                    }
                }
                .addOnFailureListener { e ->
                    Log.e("RateMealActivity", "خطأ في تحميل الملاحظات: ${e.message}")
                }
        } catch (e: Exception) {
            Log.e("RateMealActivity", "استثناء في loadHealthCompatibilityNotes: ${e.message}")
        }
    }

    private fun loadMealImageFromFirestore() {
        db.collection("recorded_meals").document(recordedMealId)
            .get(Source.CACHE)
            .addOnSuccessListener { cachedDoc ->
                if (cachedDoc.exists() && !isDestroyed && !isFinishing) {
                    mealImageBase64 = cachedDoc.getString("image") ?: cachedDoc.getString("imageBase64") ?: ""
                    if (mealImageBase64.isNotEmpty()) {
                        displayImage(mealImageBase64)
                    }
                }
            }
            .addOnFailureListener { e ->
                Log.e("RateMealActivity", "خطأ في جلب الصورة من الكاش: ${e.message}")
            }

        db.collection("recorded_meals").document(recordedMealId).get()
            .addOnSuccessListener { document ->
                if (document.exists() && !isDestroyed && !isFinishing) {
                    mealImageBase64 = document.getString("image") ?: document.getString("imageBase64") ?: ""
                    if (mealImageBase64.isNotEmpty()) {
                        displayImage(mealImageBase64)
                    } else {
                        mealImage.setImageResource(R.drawable.ic_launcher_foreground)
                    }
                }
            }
            .addOnFailureListener { e ->
                Log.e("RateMealActivity", "خطأ في تحميل الصورة: ${e.message}")
                if (!isDestroyed && !isFinishing) {
                    mealImage.setImageResource(R.drawable.ic_launcher_foreground)
                }
            }
    }

    private fun displayImage(imageBase64: String) {
        if (imageBase64.isEmpty() || isDestroyed || isFinishing) {
            if (!isDestroyed && !isFinishing) {
                mealImage.setImageResource(R.drawable.ic_launcher_foreground)
            }
            return
        }

        try {
            val decodedString = Base64.decode(imageBase64, Base64.DEFAULT)
            val decodedBitmap = BitmapFactory.decodeByteArray(
                decodedString,
                0,
                decodedString.size
            )

            if (decodedBitmap != null && !isDestroyed && !isFinishing) {
                mealImage.setImageBitmap(decodedBitmap)
                mealImage.scaleX = 0.8f
                mealImage.scaleY = 0.8f
                mealImage.alpha = 0.5f
                mealImage.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(500)
                    .start()
            } else if (!isDestroyed && !isFinishing) {
                mealImage.setImageResource(R.drawable.ic_launcher_foreground)
            }
        } catch (e: Exception) {
            Log.e("RateMealActivity", "خطأ في فك تشفير الصورة: ${e.message}")
            if (!isDestroyed && !isFinishing) {
                mealImage.setImageResource(R.drawable.ic_launcher_foreground)
            }
        }
    }

    private fun setupButtons() {
        btnSaveRating.setOnClickListener {
            if (!isSaving) {
                saveRating()
            }
        }

        btnDeleteMeal.setOnClickListener {
            deleteMeal()
        }

        btnAddFavorite.setOnClickListener {
            toggleFavorite()
        }
    }

    private fun setupBottomNavigation() {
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
                    finish()
                    true
                }
                R.id.nav_profile -> {
                    startActivity(Intent(this, HistoryActivity::class.java))
                    finish()
                    true
                }
                else -> false
            }
        }
    }

    private fun getSelectedSymptoms(): List<String> {
        val symptoms = mutableListOf<String>()
        if (cbSymptom1.isChecked) symptoms.add("ألم أو مغص في البطن")
        if (cbSymptom2.isChecked) symptoms.add("انتفاخ وغازات")
        if (cbSymptom3.isChecked) symptoms.add("حرقة")
        if (cbSymptom4.isChecked) symptoms.add("عثيان")
        if (cbSymptom5.isChecked) symptoms.add("إسهال")
        if (cbSymptom6.isChecked) symptoms.add("إمساك")
        return symptoms
    }

    private fun saveRating() {
        val symptoms = getSelectedSymptoms()
        if (symptoms.isEmpty()) {
            Toast.makeText(this, "يرجى اختيار الأعراض", Toast.LENGTH_SHORT).show()
            return
        }

        isSaving = true
        btnSaveRating.isEnabled = false

        val notes = etNotes.text.toString().trim()

        db.collection("recorded_meals").document(recordedMealId)
            .update(
                mapOf(
                    "symptoms" to symptoms,
                    "notes" to notes
                )
            )
            .addOnSuccessListener {
                if (!isDestroyed && !isFinishing) {
                    Toast.makeText(this, "✓ تم حفظ التقييم بنجاح", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .addOnFailureListener { e ->
                isSaving = false
                btnSaveRating.isEnabled = true
                if (!isDestroyed && !isFinishing) {
                    Log.e("RateMealActivity", "خطأ في الحفظ: ${e.message}")
                    Toast.makeText(this, "خطأ: فشل حفظ التقييم", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun deleteMeal() {
        if (recordedMealId.isEmpty()) {
            Toast.makeText(this, "خطأ: معرف الوجبة غير صحيح", Toast.LENGTH_SHORT).show()
            return
        }

        btnDeleteMeal.isEnabled = false

        db.collection("recorded_meals").document(recordedMealId)
            .delete()
            .addOnSuccessListener {
                if (!isDestroyed && !isFinishing) {
                    Toast.makeText(this, "✓ تم حذف الوجبة بنجاح", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this, HistoryActivity::class.java))
                    finish()
                }
            }
            .addOnFailureListener { e ->
                btnDeleteMeal.isEnabled = true
                Log.e("RateMealActivity", "خطأ في حذف الوجبة: ${e.message}")
                Toast.makeText(this, "خطأ: فشل حذف الوجبة", Toast.LENGTH_SHORT).show()
            }
    }

    private fun checkIfFavorite() {
        if (recipeId.isEmpty()) {
            return
        }

        val user = auth.currentUser ?: return

        db.collection("users").document(user.uid)
            .collection("favorites").document(recipeId)
            .get()
            .addOnSuccessListener { document ->
                if (!isDestroyed && !isFinishing) {
                    isFavorite = document.exists()
                    updateFavoriteIcon()
                }
            }
    }

    private fun toggleFavorite() {
        if (recipeId.isEmpty()) {
            Toast.makeText(this, "خطأ: معرف الوصفة غير صحيح", Toast.LENGTH_SHORT).show()
            return
        }

        val user = auth.currentUser ?: return

        if (isFavorite) {
            removeFromFavorites(user.uid)
        } else {
            addToFavorites(user.uid)
        }
    }

    private fun addToFavorites(userId: String) {
        btnAddFavorite.isEnabled = false

        val favoriteData = mapOf(
            "recipeId" to recipeId,
            "mealName" to mealName.text.toString(),
            "timestamp" to System.currentTimeMillis()
        )

        db.collection("users").document(userId)
            .collection("favorites").document(recipeId)
            .set(favoriteData)
            .addOnSuccessListener {
                if (!isDestroyed && !isFinishing) {
                    isFavorite = true
                    updateFavoriteIcon()
                    Toast.makeText(this, "✓ تم الإضافة للمفضلة", Toast.LENGTH_SHORT).show()
                    btnAddFavorite.isEnabled = true
                }
            }
            .addOnFailureListener { e ->
                btnAddFavorite.isEnabled = true
                Log.e("RateMealActivity", "خطأ في إضافة المفضلة: ${e.message}")
                Toast.makeText(this, "خطأ في إضافة المفضلة", Toast.LENGTH_SHORT).show()
            }
    }

    private fun removeFromFavorites(userId: String) {
        btnAddFavorite.isEnabled = false

        db.collection("users").document(userId)
            .collection("favorites").document(recipeId)
            .delete()
            .addOnSuccessListener {
                if (!isDestroyed && !isFinishing) {
                    isFavorite = false
                    updateFavoriteIcon()
                    Toast.makeText(this, "✓ تم الحذف من المفضلة", Toast.LENGTH_SHORT).show()
                    btnAddFavorite.isEnabled = true
                }
            }
            .addOnFailureListener { e ->
                btnAddFavorite.isEnabled = true
                Log.e("RateMealActivity", "خطأ في حذف المفضلة: ${e.message}")
                Toast.makeText(this, "خطأ في حذف المفضلة", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateFavoriteIcon() {
        btnAddFavorite.setImageResource(
            if (isFavorite) R.drawable.ic_heart else R.drawable.ic_favorite_border
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            mealImage.clearAnimation()
        } catch (e: Exception) {
            Log.e("RateMealActivity", "خطأ في onDestroy: ${e.message}")
        }
    }
}