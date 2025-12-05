package com.example.nutrizen.activities

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Base64
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.example.nutrizen.NutrizenApp
import com.example.nutrizen.R
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import android.util.Log

class AiActivity : AppCompatActivity() {

    private lateinit var btnGallery: Button
    private lateinit var btnCamera: Button
    private lateinit var btnSaveMeal: Button
    private lateinit var emptyStateText: TextView
    private lateinit var btnCancel: Button
    private lateinit var bottomNavigation: BottomNavigationView
    private lateinit var mealImageContainer: FrameLayout
    private lateinit var mealImage: ImageView
    private var resultText: TextView? = null
    private lateinit var resultScrollView: android.widget.ScrollView
    private lateinit var healthCompatibilitySection: LinearLayout
    private lateinit var compatibilityText: TextView

    private val ROBOFLOW_API_KEY = "bCRr3BDls003THk7oXl3"
    private val ROBOFLOW_ENDPOINT = "https://serverless.roboflow.com/salsabils-workspace/workflows/custom-workflow"
    private val PICK_IMAGE_REQUEST = 1
    private val CAMERA_REQUEST = 2
    private val CAMERA_PERMISSION_REQUEST = 100

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(Dispatchers.Main)

    private var currentMealData: Map<String, Any>? = null
    private var currentBase64Image: String = ""
    private val mealsCache = mutableMapOf<String, Map<String, Any>>()
    private var isRetrying: Boolean = false
    private var currentUserHealthConditions: List<String> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = getColor(R.color.beige)
        }

        WindowCompat.getInsetsController(window, window.decorView)?.isAppearanceLightStatusBars = true

        setContentView(R.layout.activity_ai)

        initViews()
        setupListeners()
        setupBottomNavigation()
        loadUserHealthConditions()
    }

    private fun initViews() {
        btnGallery = findViewById(R.id.btnGallery)
        btnCamera = findViewById(R.id.btnCamera)
        btnSaveMeal = findViewById(R.id.btnSaveMeal)
        btnCancel = findViewById(R.id.btnCancel)
        bottomNavigation = findViewById(R.id.bottomNavigation)
        mealImageContainer = findViewById(R.id.mealImageContainer)
        mealImage = findViewById(R.id.mealImage)
        emptyStateText = findViewById(R.id.emptyStateText)
        resultScrollView = findViewById(R.id.resultScrollView)
        healthCompatibilitySection = findViewById(R.id.healthCompatibilitySection)
        compatibilityText = findViewById(R.id.compatibilityText)

        resultText = findViewById(R.id.resultText)

        btnSaveMeal.visibility = android.view.View.GONE
        emptyStateText.visibility = android.view.View.VISIBLE
        btnCancel.visibility = android.view.View.GONE
        resultScrollView.visibility = android.view.View.GONE
    }

    private fun loadUserHealthConditions() {
        val userId = auth.currentUser?.uid ?: return
        db.collection("users").document(userId)
            .addSnapshotListener { documentSnapshot, error ->
                if (error != null) {
                    Log.e("AiActivity", "خطأ في تحميل الحالات الصحية: ${error.message}")
                    return@addSnapshotListener
                }

                if (documentSnapshot != null && documentSnapshot.exists()) {
                    val conditions = documentSnapshot.get("healthConditions") as? List<String> ?: emptyList()
                    currentUserHealthConditions = conditions
                    Log.d("AiActivity", "تم تحميل الحالات الصحية: $currentUserHealthConditions")
                }
            }
    }

    private fun setupListeners() {
        btnGallery.setOnClickListener {
            if (isRetrying) {
                isRetrying = false
                btnGallery.text = "المعرض"
                scope.launch {
                    sendToRoboflowAPI(currentBase64Image)
                }
            } else {
                openGallery()
            }
        }

        btnCamera.setOnClickListener {
            checkCameraPermission()
        }

        btnSaveMeal.setOnClickListener { saveMealToHistory() }
        btnCancel.setOnClickListener { clearMealData() }
    }

    private fun checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            openCamera()
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION_REQUEST)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == CAMERA_PERMISSION_REQUEST) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                openCamera()
            } else {
                Toast.makeText(this, "تم رفض صلاحية الكاميرا", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openCamera() {
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        intent.putExtra("android.intent.extras.CAMERA_FACING", 0)
        startActivityForResult(intent, CAMERA_REQUEST)
    }

    private fun clearMealData() {
        currentMealData = null
        currentBase64Image = ""
        resultText?.text = ""
        mealImage.setImageResource(android.R.color.transparent)
        mealImage.visibility = android.view.View.GONE
        btnSaveMeal.visibility = android.view.View.GONE
        emptyStateText.visibility = android.view.View.VISIBLE
        btnCancel.visibility = android.view.View.GONE
        resultScrollView.visibility = android.view.View.GONE
        healthCompatibilitySection.visibility = android.view.View.GONE
        isRetrying = false
        btnGallery.text = "المعرض"
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK).apply { type = "image/*" }
        startActivityForResult(intent, PICK_IMAGE_REQUEST)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == RESULT_OK && data != null) {
            val imageUri = data.data ?: return
            mealImage.setImageURI(imageUri)
            mealImage.visibility = android.view.View.VISIBLE
            emptyStateText.visibility = android.view.View.GONE
            resultScrollView.visibility = android.view.View.VISIBLE
            healthCompatibilitySection.visibility = android.view.View.GONE
            isRetrying = false
            btnGallery.text = "المعرض"

            scope.launch {
                try {
                    if (isDestroyed || isFinishing) return@launch
                    resultText?.text = "جاري معالجة الصورة..."

                    val base64Image = withContext(Dispatchers.IO) {
                        imageUriToBase64(imageUri)
                    }

                    if (isDestroyed || isFinishing) return@launch
                    if (base64Image.isNotEmpty()) {
                        currentBase64Image = base64Image
                        sendToRoboflowAPI(base64Image)
                    } else {
                        resultText?.text = "فشل تحويل الصورة"
                        Toast.makeText(this@AiActivity, "فشل تحويل الصورة", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    if (!isDestroyed && !isFinishing) {
                        resultText?.text = "خطأ: ${e.message}"
                        Toast.makeText(this@AiActivity, "خطأ: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        } else if (requestCode == CAMERA_REQUEST && resultCode == RESULT_OK && data != null) {
            val bitmap = data.getParcelableExtra<Bitmap>("data")
            if (bitmap != null) {
                mealImage.scaleType = ImageView.ScaleType.FIT_CENTER
                mealImage.setImageBitmap(bitmap)
                mealImage.visibility = android.view.View.VISIBLE
                emptyStateText.visibility = android.view.View.GONE
                resultScrollView.visibility = android.view.View.VISIBLE
                healthCompatibilitySection.visibility = android.view.View.GONE
                isRetrying = false
                btnGallery.text = "المعرض"

                scope.launch {
                    try {
                        if (isDestroyed || isFinishing) return@launch
                        resultText?.text = "جاري معالجة الصورة..."

                        val base64Image = withContext(Dispatchers.IO) {
                            bitmapToBase64(bitmap)
                        }

                        if (isDestroyed || isFinishing) return@launch
                        if (base64Image.isNotEmpty()) {
                            currentBase64Image = base64Image
                            sendToRoboflowAPI(base64Image)
                        } else {
                            resultText?.text = "فشل تحويل الصورة"
                            Toast.makeText(this@AiActivity, "فشل تحويل الصورة", Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        if (!isDestroyed && !isFinishing) {
                            resultText?.text = "خطأ: ${e.message}"
                            Toast.makeText(this@AiActivity, "خطأ: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }

    private fun imageUriToBase64(imageUri: Uri): String {
        return try {
            val inputStream = contentResolver.openInputStream(imageUri) ?: return ""
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            val compressedBitmap = compressBitmap(bitmap, 1024, 1024)
            val byteArrayOutputStream = ByteArrayOutputStream()
            compressedBitmap.compress(Bitmap.CompressFormat.JPEG, 85, byteArrayOutputStream)
            val byteArray = byteArrayOutputStream.toByteArray()
            Base64.encodeToString(byteArray, Base64.DEFAULT)
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        return try {
            val compressedBitmap = compressBitmap(bitmap, 1024, 1024)
            val byteArrayOutputStream = ByteArrayOutputStream()
            compressedBitmap.compress(Bitmap.CompressFormat.JPEG, 85, byteArrayOutputStream)
            val byteArray = byteArrayOutputStream.toByteArray()
            Base64.encodeToString(byteArray, Base64.DEFAULT)
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }

    private fun compressBitmap(bitmap: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        var width = bitmap.width
        var height = bitmap.height
        if (width <= maxWidth && height <= maxHeight) return bitmap
        val ratio = width.toFloat() / height.toFloat()
        if (width > height) {
            width = maxWidth
            height = (maxWidth / ratio).toInt()
        } else {
            height = maxHeight
            width = (maxHeight * ratio).toInt()
        }
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private suspend fun sendToRoboflowAPI(base64Image: String) {
        try {
            resultText?.text = "جاري معالجة الصورة..."
            val responseBody = withContext(Dispatchers.IO) {
                callRoboflowAPI(base64Image)
            }
            Log.d("API_RESPONSE", "Response: $responseBody")
            if (responseBody.isEmpty()) {
                resultText?.text = "فشل الاتصال بـ API"
                showRetryMode()
                return
            }
            val jsonResponse = JSONObject(responseBody)
            val className = extractClassNameFromJson(jsonResponse)
            Log.d("EXTRACTED_CLASS", "className = $className")
            if (className.isEmpty()) {
                resultText?.text = "لم يتم التعرف على الوجبة"
                Toast.makeText(this@AiActivity, "لم يتمكن من التعرف على الوجبة", Toast.LENGTH_SHORT).show()
                showRetryMode()
                return
            }
            resultText?.text = "تم التعرف: $className\nجاري جلب المعلومات..."
            getMealDataFromFirestore(className)
        } catch (e: Exception) {
            resultText?.text = "خطأ: ${e.message}"
            Toast.makeText(this@AiActivity, "خطأ: ${e.message}", Toast.LENGTH_LONG).show()
            Log.e("AiActivity", "Error: ${e.message}")
            showRetryMode()
        }
    }

    private fun showRetryMode() {
        isRetrying = true
        btnGallery.text = "إعادة المحاولة"
        btnCancel.visibility = android.view.View.VISIBLE
    }

    private fun callRoboflowAPI(base64Image: String): String {
        return try {
            val requestBody = JSONObject()
            requestBody.put("api_key", ROBOFLOW_API_KEY)
            val inputsObj = JSONObject()
            val imageObj = JSONObject()
            imageObj.put("type", "base64")
            imageObj.put("value", base64Image)
            inputsObj.put("image", imageObj)
            requestBody.put("inputs", inputsObj)

            val request = Request.Builder()
                .url(ROBOFLOW_ENDPOINT)
                .post(requestBody.toString().toRequestBody("application/json".toMediaType()))
                .addHeader("Content-Type", "application/json")
                .build()

            Log.d("AiActivity", "API Request: $requestBody")
            val response = httpClient.newCall(request).execute()
            val result = response.body?.string() ?: ""
            Log.d("AiActivity", "API Response Code: ${response.code}")
            Log.d("AiActivity", "API Response: $result")
            result
        } catch (e: Exception) {
            Log.e("AiActivity", "API Error: ${e.message}", e)
            ""
        }
    }

    private fun extractClassNameFromJson(jsonResponse: JSONObject): String {
        return try {
            val outputs = jsonResponse.optJSONArray("outputs")
            if (outputs == null || outputs.length() == 0) return ""
            val firstOutput = outputs.getJSONObject(0)
            val predictionsObj = firstOutput.optJSONObject("predictions") ?: return ""
            val predictionsList = predictionsObj.optJSONArray("predictions") ?: return ""
            if (predictionsList.length() == 0) return ""
            val topPrediction = predictionsList.getJSONObject(0)
            topPrediction.optString("class", "")
        } catch (e: Exception) {
            Log.e("AiActivity", "Parse Error: ${e.message}")
            ""
        }
    }

    private fun getMealDataFromFirestore(className: String) {
        if (mealsCache.containsKey(className)) {
            displayMealData(mealsCache[className]!!)
            return
        }

        healthCompatibilitySection.visibility = android.view.View.GONE

        scope.launch {
            try {
                Log.d("AiActivity", "البحث عن الوجبة: $className")

                val querySnapshot = withContext(Dispatchers.IO) {
                    db.collection("meals").get().await()
                }

                Log.d("AiActivity", "عدد الوجبات: ${querySnapshot.size()}")

                var foundMeal: Map<String, Any>? = null

                for (document in querySnapshot.documents) {
                    val data = document.data ?: continue
                    val nameEn = data["name_en"] as? String ?: ""

                    Log.d("AiActivity", "مقارنة: '$className' مع '$nameEn'")

                    if (nameEn.equals(className, ignoreCase = true)) {
                        foundMeal = data
                        mealsCache[className] = data
                        Log.d("AiActivity", "تم العثور على الوجبة: $nameEn")
                        break
                    }
                }

                if (foundMeal != null) {
                    displayMealData(foundMeal)
                } else {
                    resultText?.text = "لم يتم العثور على معلومات الوجبة"
                    Toast.makeText(this@AiActivity, "الوجبة غير موجودة في قاعدة البيانات", Toast.LENGTH_SHORT).show()
                    Log.e("AiActivity", "لم يتم العثور على الوجبة: $className")
                    showRetryMode()
                }
            } catch (e: Exception) {
                resultText?.text = "خطأ: ${e.message}"
                Toast.makeText(this@AiActivity, "خطأ: ${e.message}", Toast.LENGTH_LONG).show()
                Log.e("AiActivity", "خطأ في Firestore: ${e.message}")
                showRetryMode()
            }
        }
    }

    private fun displayMealData(mealData: Map<String, Any>) {
        currentMealData = mealData

        Log.d("AiActivity", "=== Meal Data ===")
        for ((key, value) in mealData) {
            Log.d("AiActivity", "Key: $key, Value: $value, Type: ${value?.javaClass?.simpleName}")
        }

        val formattedText = formatMealInfo(mealData)
        resultText?.text = formattedText

        showHealthCompatibility(mealData)

        btnSaveMeal.visibility = android.view.View.VISIBLE
        emptyStateText.visibility = android.view.View.GONE
        btnCancel.visibility = android.view.View.VISIBLE
        resultScrollView.visibility = android.view.View.VISIBLE
        isRetrying = false
        btnGallery.text = "المعرض"
    }

    private fun showHealthCompatibility(mealData: Map<String, Any>) {
        val unsafeForText = (mealData["Unsafe_for"] as? String) ?: ""

        Log.d("HealthCompatibility", "=== showHealthCompatibility Called ===")
        Log.d("HealthCompatibility", "User Conditions: $currentUserHealthConditions")
        Log.d("HealthCompatibility", "User Conditions Count: ${currentUserHealthConditions.size}")
        Log.d("HealthCompatibility", "Unsafe For Text: $unsafeForText")

        if (unsafeForText.isEmpty()) {
            Log.d("HealthCompatibility", "unsafe_for is empty, hiding section")
            healthCompatibilitySection.visibility = android.view.View.GONE
            return
        }

        healthCompatibilitySection.visibility = android.view.View.VISIBLE
        Log.d("HealthCompatibility", "Section made VISIBLE")

        if (currentUserHealthConditions.isEmpty()) {
            Log.d("HealthCompatibility", "No health conditions, showing safe message")
            val safeMessage = android.text.SpannableStringBuilder()
            val boldSpan = android.text.style.StyleSpan(android.graphics.Typeface.BOLD)
            val greenColor = android.text.style.ForegroundColorSpan(getColor(android.R.color.holo_green_dark))

            safeMessage.append("هذه الوجبة آمنة للاستهلاك بناءً على حالتك الصحية")
            safeMessage.setSpan(boldSpan, 0, safeMessage.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            safeMessage.setSpan(greenColor, 0, safeMessage.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

            compatibilityText.text = safeMessage
            return
        }

        val incompatibleConditions = mutableListOf<String>()

        for (userCondition in currentUserHealthConditions) {
            Log.d("HealthCompatibility", "Checking condition: '$userCondition'")

            if (unsafeForText.contains(userCondition, ignoreCase = true)) {
                incompatibleConditions.add(userCondition)
                Log.d("HealthCompatibility", "✓ Found incompatible: $userCondition")
            }
        }

        Log.d("HealthCompatibility", "Total incompatible: ${incompatibleConditions.size}")

        val result = android.text.SpannableStringBuilder()

        if (incompatibleConditions.isNotEmpty()) {
            val boldSpan = android.text.style.StyleSpan(android.graphics.Typeface.BOLD)
            val redColor = android.text.style.ForegroundColorSpan(getColor(android.R.color.holo_red_dark))
            val smallSpan = android.text.style.RelativeSizeSpan(0.85f)

            val mainText = "⚠️ تحذير: هذه الوجبة قد تكون غير آمنة لحالتك الصحية"
            val mainStart = result.length
            result.append(mainText)
            result.setSpan(boldSpan, mainStart, result.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            result.setSpan(redColor, mainStart, result.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

            result.append("\n")

            for (condition in incompatibleConditions) {
                result.append("• $condition\n")
            }

            val disclaimerStart = result.length
            val disclaimer = "قد لا يكون تحليل الذكاء الاصطناعي دقيقًا بشكل كامل بسبب المكونات الغير مرئيه، لذا يُفضّل مراجعة طبيبك للتأكد."
            result.append(disclaimer)
            result.setSpan(android.text.style.RelativeSizeSpan(0.75f), disclaimerStart, result.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            result.setSpan(android.text.style.ForegroundColorSpan(getColor(android.R.color.holo_red_dark)), disclaimerStart, result.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

            compatibilityText.text = result
            compatibilityText.textAlignment = android.view.View.TEXT_ALIGNMENT_CENTER
        } else {
            val boldSpan = android.text.style.StyleSpan(android.graphics.Typeface.BOLD)
            val greenColor = android.text.style.ForegroundColorSpan(getColor(android.R.color.holo_green_dark))

            result.append("هذه الوجبة آمنة للاستهلاك بناءً على حالتك الصحية")
            result.setSpan(boldSpan, 0, result.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            result.setSpan(greenColor, 0, result.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            val disclaimerStart = result.length
            result.append("\n")
            val disclaimer = "قد لا يكون تحليل الذكاء الاصطناعي دقيقًا بشكل كامل بسبب المكونات الغير مرئيه، لذا يُفضّل مراجعة طبيبك للتأكد."
            result.append(disclaimer)
            result.setSpan(android.text.style.RelativeSizeSpan(0.75f), disclaimerStart, result.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            result.setSpan(android.text.style.ForegroundColorSpan(getColor(android.R.color.holo_green_dark)), disclaimerStart, result.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

            compatibilityText.text = result
            compatibilityText.textAlignment = android.view.View.TEXT_ALIGNMENT_CENTER
        }

    }

    private fun extractArabicName(condition: String): String {
        return try {
            val startIndex = condition.indexOf("(")
            val endIndex = condition.indexOf(")")
            if (startIndex != -1 && endIndex != -1 && startIndex < endIndex) {
                condition.substring(startIndex + 1, endIndex).trim()
            } else {
                condition.split("(").getOrNull(0)?.trim() ?: condition
            }
        } catch (e: Exception) {
            condition
        }
    }

    private fun formatMealInfo(mealData: Map<String, Any>): CharSequence {
        val nameAr = mealData["name_ar"] as? String ?: "وجبة"
        val carbs = (mealData["carbs"] as? Number)?.toInt() ?: (mealData["carbs"] as? String)?.toIntOrNull() ?: 0
        val fats = (mealData["fats"] as? Number)?.toInt() ?: (mealData["fats"] as? String)?.toIntOrNull() ?: 0
        val calories = (mealData["calories"] as? Number)?.toInt() ?: (mealData["calories"] as? String)?.toIntOrNull() ?: 0
        val protein = (mealData["protein"] as? Number)?.toInt() ?: (mealData["protein"] as? String)?.toIntOrNull() ?: 0
        val tip = mealData["tip"] as? String ?: ""

        val result = android.text.SpannableStringBuilder()

        val boldSpan = android.text.style.StyleSpan(android.graphics.Typeface.BOLD)

        var start = result.length
        result.append("الوجبة: ")
        var end = result.length
        result.setSpan(boldSpan, start, end, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        result.append("$nameAr\n")

        start = result.length
        result.append("المعلومات الغذائية:")
        end = result.length
        result.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, end, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        result.append("\n")

        start = result.length
        result.append("السعرات: ")
        end = result.length
        result.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, end, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        result.append("$calories\n")

        start = result.length
        result.append("البروتين: ")
        end = result.length
        result.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, end, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        result.append("$protein\n")

        start = result.length
        result.append("الكربوهيدرات: ")
        end = result.length
        result.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, end, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        result.append("$carbs\n")

        start = result.length
        result.append("الدهون: ")
        end = result.length
        result.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, end, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        result.append("$fats\n")

        if (tip.isNotEmpty()) {
            start = result.length
            result.append("النصيحة: ")
            end = result.length
            result.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, end, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            result.append("$tip")
        }

        return result
    }

    private fun saveMealToHistory() {
        if (currentMealData == null || currentBase64Image.isEmpty()) {
            Toast.makeText(this, "الرجاء البحث عن وجبة أولاً", Toast.LENGTH_SHORT).show()
            return
        }

        if (isDestroyed || isFinishing) return

        scope.launch {
            try {
                if (isDestroyed || isFinishing) return@launch
                val userId = auth.currentUser?.uid
                if (userId == null) {
                    Toast.makeText(this@AiActivity, "يرجى تسجيل الدخول أولاً", Toast.LENGTH_SHORT).show()
                    return@launch
                }

                resultText?.text = "جاري تسجيل الوجبة..."
                btnSaveMeal.isEnabled = false

                val recordedMealId = "${System.currentTimeMillis()}"
                val calories = (currentMealData?.get("calories") as? Number)?.toInt() ?: (currentMealData?.get("calories") as? String)?.toIntOrNull() ?: 0
                val protein = (currentMealData?.get("protein") as? Number)?.toInt() ?: (currentMealData?.get("protein") as? String)?.toIntOrNull() ?: 0
                val carbs = (currentMealData?.get("carbs") as? Number)?.toInt() ?: (currentMealData?.get("carbs") as? String)?.toIntOrNull() ?: 0
                val fats = (currentMealData?.get("fats") as? Number)?.toInt() ?: (currentMealData?.get("fats") as? String)?.toIntOrNull() ?: 0

                val healthNotes = generateHealthCompatibilityNotes()

                val recordedMealData = hashMapOf<String, Any>(
                    "id" to recordedMealId,
                    "userId" to userId,
                    "recipeName" to (currentMealData?.get("name_ar") ?: "وجبة"),
                    "mealType" to (currentMealData?.get("name_en") ?: ""),
                    "calories" to calories,
                    "protein" to protein,
                    "carbs" to carbs,
                    "fats" to fats,
                    "image" to currentBase64Image,
                    "recordedAt" to System.currentTimeMillis(),
                    "rating" to 0,
                    "symptoms" to emptyList<String>(),
                    "notes" to healthNotes
                )

                withContext(Dispatchers.IO) {
                    db.collection("recorded_meals")
                        .document(recordedMealId)
                        .set(recordedMealData)
                        .await()
                }

                if (isDestroyed || isFinishing) return@launch
                btnSaveMeal.isEnabled = true
                Toast.makeText(this@AiActivity, "تم تسجيل الوجبة بنجاح", Toast.LENGTH_SHORT).show()

                currentMealData = null
                currentBase64Image = ""
                resultText?.text = ""
                mealImage.visibility = android.view.View.GONE
                btnSaveMeal.visibility = android.view.View.GONE
                emptyStateText.visibility = android.view.View.VISIBLE
                btnCancel.visibility = android.view.View.GONE
                resultScrollView.visibility = android.view.View.GONE
                healthCompatibilitySection.visibility = android.view.View.GONE
                isRetrying = false
                btnGallery.text = "المعرض"
            } catch (e: Exception) {
                if (!isDestroyed && !isFinishing) {
                    btnSaveMeal.isEnabled = true
                    Toast.makeText(this@AiActivity, "خطأ: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("AiActivity", "خطأ: ${e.message}")
                }
            }
        }
    }

    private fun generateHealthCompatibilityNotes(): String {
        val unsafeForText = (currentMealData?.get("Unsafe_for") as? String) ?: ""

        if (unsafeForText.isEmpty()) {
            return "التوافق الصحي: لا توجد معلومات عن الحالات غير الآمنة"
        }

        if (currentUserHealthConditions.isEmpty()) {
            return "التوافق الصحي: هذه الوجبة آمنة للاستهلاك بناءً على حالتك الصحية"
        }

        val incompatibleConditions = mutableListOf<String>()

        for (userCondition in currentUserHealthConditions) {
            if (unsafeForText.contains(userCondition, ignoreCase = true)) {
                incompatibleConditions.add(userCondition)
            }
        }

        return if (incompatibleConditions.isNotEmpty()) {
            "⚠️ تحذير: هذه الوجبة قد تكون غير آمنة لحالتك الصحية\nالحالات غير المتوافقة: ${incompatibleConditions.joinToString(", ")}\n\nملاحظة: قد لا يكون تحليل الذكاء الاصطناعي دقيقًا بشكل كامل، يُفضّل مراجعة طبيبك للتأكد."
        } else {
            "التوافق الصحي: هذه الوجبة آمنة للاستهلاك بناءً على حالتك الصحية"
        }
    }

    private fun setupBottomNavigation() {
        bottomNavigation.selectedItemId = R.id.nav_ai
        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, HomeActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_ai -> true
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
        try {
            scope.cancel()
        } catch (e: Exception) {
            Log.e("AiActivity", "خطأ: ${e.message}")
        }
    }

    override fun onPause() {
        super.onPause()
        try {
            if (isFinishing) scope.cancel()
        } catch (e: Exception) {
            Log.e("AiActivity", "خطأ: ${e.message}")
        }
    }
}