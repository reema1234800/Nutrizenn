package com.example.nutrizen.adapters

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.nutrizen.R
import com.example.nutrizen.models.RecordedMeal
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

class HistoryMealAdapter(
    private var meals: List<RecordedMeal>,
    private val onRateClick: (RecordedMeal) -> Unit,
    private val onDeleteClick: (RecordedMeal) -> Unit
) : RecyclerView.Adapter<HistoryMealAdapter.HistoryMealViewHolder>() {

    private val imageCache = mutableMapOf<String, Bitmap>()
    private val mainHandler = Handler(Looper.getMainLooper())

    class HistoryMealViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val mealImage: ImageView = view.findViewById(R.id.mealImage)
        val mealName: TextView = view.findViewById(R.id.mealName)
        val btnRateMeal: Button = view.findViewById(R.id.btnRateMeal)
        val btnDeleteMeal: Button = view.findViewById(R.id.btnDeleteMeal)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryMealViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_history_meal, parent, false)
        Log.d("HistoryMealAdapter", "تم إنشاء ViewHolder جديد")
        return HistoryMealViewHolder(view)
    }

    override fun onBindViewHolder(holder: HistoryMealViewHolder, position: Int) {
        try {
            Log.d("HistoryMealAdapter", "ربط العنصر في الموضع: $position من ${meals.size}")

            if (position < 0 || position >= meals.size) {
                Log.w("HistoryMealAdapter", "موضع غير صحيح: $position")
                return
            }

            val meal = meals[position]
            Log.d("HistoryMealAdapter", "ربط الوجبة: ${meal.name}")

            holder.mealName.text = meal.name

            if (meal.image.isNotEmpty()) {
                if (imageCache.containsKey(meal.image)) {
                    holder.mealImage.setImageBitmap(imageCache[meal.image])
                    Log.d("HistoryMealAdapter", "تم تحميل الصورة من الذاكرة")
                } else {
                    holder.mealImage.setImageResource(R.drawable.ic_launcher_foreground)
                    loadImageAsync(meal.image, holder.mealImage, position)
                }
            } else {
                holder.mealImage.setImageResource(R.drawable.ic_launcher_foreground)
            }

            holder.btnRateMeal.setOnClickListener {
                if (position < meals.size) {
                    onRateClick(meals[position])
                }
            }

            holder.btnDeleteMeal.setOnClickListener {
                if (position < meals.size) {
                    onDeleteClick(meals[position])
                }
            }
        } catch (e: Exception) {
            Log.e("HistoryMealAdapter", "خطأ في ربط العنصر: ${e.message}", e)
        }
    }

    private fun loadImageAsync(imageBase64: String, imageView: ImageView, position: Int) {
        thread(start = true, isDaemon = true) {
            try {
                val decodedString = Base64.decode(imageBase64, Base64.DEFAULT)
                var bitmap = BitmapFactory.decodeByteArray(
                    decodedString,
                    0,
                    decodedString.size
                )

                if (bitmap != null && (bitmap.width > 600 || bitmap.height > 600)) {
                    bitmap = scaleBitmap(bitmap, 400)
                }

                if (bitmap != null) {
                    imageCache[imageBase64] = bitmap
                    mainHandler.post {
                        if (position < meals.size && meals[position].image == imageBase64) {
                            imageView.setImageBitmap(bitmap)
                            Log.d("HistoryMealAdapter", "تم تحميل الصورة من Base64")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("HistoryMealAdapter", "خطأ في فك تشفير الصورة: ${e.message}")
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

    override fun getItemCount(): Int {
        Log.d("HistoryMealAdapter", "عدد العناصر: ${meals.size}")
        return meals.size
    }

    fun updateMeals(newMeals: List<RecordedMeal>) {
        try {
            Log.d("HistoryMealAdapter", "تحديث الوجبات من ${meals.size} إلى ${newMeals.size}")
            meals = newMeals
            notifyDataSetChanged()
            Log.d("HistoryMealAdapter", "تم تحديث العناصر بنجاح")
        } catch (e: Exception) {
            Log.e("HistoryMealAdapter", "خطأ في تحديث الوجبات: ${e.message}", e)
        }
    }
}