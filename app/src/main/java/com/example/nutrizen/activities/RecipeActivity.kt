package com.example.nutrizen.activities

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.ForegroundColorSpan
import android.graphics.Typeface
import android.util.Base64
import android.util.Log
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import com.example.nutrizen.R
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import com.google.firebase.auth.FirebaseAuth
import kotlin.concurrent.thread

class RecipeActivity : AppCompatActivity() {

    private lateinit var ivRecipeImage: ImageView
    private lateinit var tvRecipeName: TextView
    private lateinit var tvCalories: TextView
    private lateinit var tvProtein: TextView
    private lateinit var tvCarbs: TextView
    private lateinit var tvFats: TextView
    private lateinit var tvIngredients: TextView
    private lateinit var tvPreparation: TextView
    private lateinit var tvAllergens: TextView
    private lateinit var btnAddFavorite: ImageButton
    private lateinit var btnRecordMeal: Button
    private lateinit var bottomNavigation: BottomNavigationView

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var currentRecipe: com.example.nutrizen.models.Recipe? = null
    private var isFavorite = false
    private var isRecorded = false
    private var isProcessing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_recipe)

        initViews()
        setupButtons()
        setupBottomNavigation()
        loadRecipeData()
    }

    private fun initViews() {
        ivRecipeImage = findViewById(R.id.ivRecipeImage)
        tvRecipeName = findViewById(R.id.tvRecipeName)
        tvCalories = findViewById(R.id.tvCalories)
        tvProtein = findViewById(R.id.tvProtein)
        tvCarbs = findViewById(R.id.tvCarbs)
        tvFats = findViewById(R.id.tvFats)
        tvIngredients = findViewById(R.id.tvIngredients)
        tvPreparation = findViewById(R.id.tvPreparation)
        tvAllergens = findViewById(R.id.tvAllergens)
        btnAddFavorite = findViewById(R.id.btnAddFavorite)
        btnRecordMeal = findViewById(R.id.btnRecordMeal)
        bottomNavigation = findViewById(R.id.bottomNavigation)
    }

    private fun loadRecipeData() {
        val recipeId = intent.getIntExtra("RECIPE_ID", -1)
        if (recipeId == -1) return

        db.collection("recipes")
            .whereEqualTo("id", recipeId)
            .get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.documents.isNotEmpty()) {
                    val document = snapshot.documents.first()
                    currentRecipe = document.toObject(com.example.nutrizen.models.Recipe::class.java)

                    if (currentRecipe != null) {
                        displayRecipeData()
                        checkIfFavorite(recipeId.toString())
                        checkIfRecorded(recipeId.toString())
                    }
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "خطأ: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun displayRecipeData() {
        currentRecipe?.let { recipe ->
            tvRecipeName.text = recipe.name
            tvCalories.text = createBoldLabel("السعرات الحرارية: ", "${recipe.calories} kcal")
            tvProtein.text = createBoldLabel("البروتين: ", "${recipe.protein}g")
            tvCarbs.text = createBoldLabel("الكربوهيدرات: ", "${recipe.carbs}g")
            tvFats.text = createBoldLabel("الدهون: ", "${recipe.fats}g")

            tvIngredients.text = createBoldLabel("المكونات: ", recipe.ingredients)
            tvPreparation.text = createBoldLabel("طريقة التحضير: ", recipe.preparation_method)
            tvAllergens.text = createBoldLabel("مسببات الحساسية: ", if (recipe.allergens.isNotEmpty()) recipe.allergens else "لا توجد مواد مسببة للحساسية")

            displayImageAsync(recipe.image)
        }
    }

    private fun createBoldLabel(label: String, content: String): SpannableStringBuilder {
        val builder = SpannableStringBuilder(label + content)
        builder.setSpan(
            StyleSpan(Typeface.BOLD),
            0,
            label.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        builder.setSpan(
            ForegroundColorSpan(Color.parseColor("#333333")),
            0,
            label.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        return builder
    }

    private fun displayImageAsync(imageBase64: String) {
        if (imageBase64.isEmpty()) {
            ivRecipeImage.setImageResource(R.drawable.ic_launcher_foreground)
            return
        }

        thread(start = true) {
            try {
                val decodedString = Base64.decode(imageBase64, Base64.DEFAULT)
                var bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)

                if (bitmap != null && (bitmap.width > 1000 || bitmap.height > 1000)) {
                    bitmap = scaleBitmap(bitmap, 800)
                }

                if (bitmap != null) {
                    val bitmapWithBg = addBeigeBg(bitmap)
                    mainHandler.post {
                        ivRecipeImage.setImageBitmap(bitmapWithBg)
                    }
                } else {
                    mainHandler.post {
                        ivRecipeImage.setImageResource(R.drawable.ic_launcher_foreground)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("RecipeActivity", "خطأ في الصورة: ${e.message}")
                mainHandler.post {
                    ivRecipeImage.setImageResource(R.drawable.ic_launcher_foreground)
                }
            }
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxSize: Int): Bitmap {
        return try {
            val width = bitmap.width
            val height = bitmap.height
            val ratio = width.toFloat() / height.toFloat()

            val newWidth: Int
            val newHeight: Int

            if (width > height) {
                newWidth = maxSize
                newHeight = (maxSize / ratio).toInt()
            } else {
                newHeight = maxSize
                newWidth = (maxSize * ratio).toInt()
            }

            Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
        } catch (e: Exception) {
            bitmap
        }
    }

    private fun addBeigeBg(bitmap: Bitmap): Bitmap {
        return try {
            val beige = Color.parseColor("#F6F4EE")
            val newBitmap = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(newBitmap)
            canvas.drawColor(beige)
            canvas.drawBitmap(bitmap, 0f, 0f, null)
            newBitmap
        } catch (e: Exception) {
            bitmap
        }
    }

    private fun checkIfFavorite(recipeId: String) {
        val userId = auth.currentUser?.uid ?: return

        db.collection("favorites")
            .whereEqualTo("userId", userId)
            .whereEqualTo("recipeId", recipeId)
            .get(Source.CACHE)
            .addOnSuccessListener { cachedSnapshot ->
                isFavorite = cachedSnapshot.documents.isNotEmpty()
                updateFavoriteButton()
            }

        db.collection("favorites")
            .whereEqualTo("userId", userId)
            .whereEqualTo("recipeId", recipeId)
            .get()
            .addOnSuccessListener { snapshot ->
                isFavorite = snapshot.documents.isNotEmpty()
                updateFavoriteButton()
            }
    }

    private fun checkIfRecorded(recipeId: String) {
        val userId = auth.currentUser?.uid ?: return

        db.collection("recorded_meals")
            .whereEqualTo("userId", userId)
            .whereEqualTo("recipeId", recipeId)
            .get(Source.CACHE)
            .addOnSuccessListener { cachedSnapshot ->
                isRecorded = cachedSnapshot.documents.isNotEmpty()
                updateRecordButton()
            }

        db.collection("recorded_meals")
            .whereEqualTo("userId", userId)
            .whereEqualTo("recipeId", recipeId)
            .get()
            .addOnSuccessListener { snapshot ->
                isRecorded = snapshot.documents.isNotEmpty()
                updateRecordButton()
            }
    }

    private fun updateFavoriteButton() {
        if (isFavorite) {
            btnAddFavorite.setColorFilter(Color.RED)
        } else {
            btnAddFavorite.setColorFilter(Color.BLACK)
        }
    }

    private fun updateRecordButton() {
        if (isRecorded) {
            btnRecordMeal.text = "✓ تم الإضافة"
            btnRecordMeal.isEnabled = false
        } else {
            btnRecordMeal.text = "إضافة+"
            btnRecordMeal.isEnabled = true
        }
    }

    private fun setupButtons() {
        btnAddFavorite.setOnClickListener {
            if (currentRecipe != null && !isProcessing) {
                isProcessing = true
                toggleFavorite()
            }
        }

        btnRecordMeal.setOnClickListener {
            if (currentRecipe != null && !isProcessing && !isRecorded) {
                recordMeal()
            }
        }
    }

    private fun toggleFavorite() {
        val userId = auth.currentUser?.uid
        if (userId == null) {
            isProcessing = false
            Toast.makeText(this, "يرجى تسجيل الدخول أولاً", Toast.LENGTH_SHORT).show()
            return
        }

        val recipeId = currentRecipe!!.id.toString()

        if (isFavorite) {
            db.collection("favorites")
                .document("${userId}_${recipeId}")
                .delete()
                .addOnSuccessListener {
                    isFavorite = false
                    isProcessing = false
                    updateFavoriteButton()
                    Toast.makeText(this, "✓ تم حذف من المفضلة", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener { e ->
                    isProcessing = false
                    Toast.makeText(this, "خطأ: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        } else {
            val favoriteId = "${userId}_${recipeId}"
            val favorite = hashMapOf(
                "userId" to userId,
                "recipeId" to recipeId,
                "addedAt" to System.currentTimeMillis()
            )

            db.collection("favorites").document(favoriteId).set(favorite)
                .addOnSuccessListener {
                    isFavorite = true
                    isProcessing = false
                    updateFavoriteButton()
                    Toast.makeText(this, "✓ تمت إضافة للمفضلة", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener { e ->
                    isProcessing = false
                    Toast.makeText(this, "خطأ: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun recordMeal() {
        val userId = auth.currentUser?.uid
        if (userId == null) {
            Toast.makeText(this, "يرجى تسجيل الدخول أولاً", Toast.LENGTH_SHORT).show()
            return
        }

        isProcessing = true
        btnRecordMeal.isEnabled = false

        currentRecipe?.let { recipe ->
            val recordedMealId = "${recipe.id}_${System.currentTimeMillis()}"

            val recordedMeal = hashMapOf(
                "id" to recordedMealId,
                "recipeId" to recipe.id.toString(),
                "userId" to userId,
                "recipeName" to recipe.name,
                "mealType" to recipe.meal_type,
                "calories" to recipe.calories,
                "protein" to recipe.protein,
                "carbs" to recipe.carbs,
                "fats" to recipe.fats,
                "image" to recipe.image,
                "recordedAt" to System.currentTimeMillis(),
                "rating" to 0,
                "symptoms" to emptyList<String>(),
                "notes" to ""
            )

            db.collection("recorded_meals").document(recordedMealId).set(recordedMeal)
                .addOnSuccessListener {
                    isRecorded = true
                    updateRecordButton()
                    Toast.makeText(this, "✓ تم تسجيل الوجبة بنجاح", Toast.LENGTH_SHORT).show()

                    mainHandler.postDelayed({
                        navigateToRateMeal(recordedMealId)
                    }, 500)
                }
                .addOnFailureListener { e ->
                    isProcessing = false
                    btnRecordMeal.isEnabled = true
                    Toast.makeText(this, "خطأ: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun navigateToRateMeal(recordedMealId: String) {
        try {
            val intent = Intent(this, RateMealActivity::class.java)
            intent.putExtra("RECORDED_MEAL_ID", recordedMealId)
            intent.putExtra("MEAL_NAME", currentRecipe?.name ?: "وجبة")
            startActivity(intent)
        } catch (e: Exception) {
            Log.e("RecipeActivity", "خطأ في الانتقال: ${e.message}")
            Toast.makeText(this, "خطأ في الانتقال للتقييم", Toast.LENGTH_SHORT).show()
        }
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
                    finish()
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

    override fun onDestroy() {
        super.onDestroy()
    }
}