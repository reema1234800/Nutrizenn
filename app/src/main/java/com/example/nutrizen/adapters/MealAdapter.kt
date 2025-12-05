package com.example.nutrizen.adapters

import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.example.nutrizen.R
import com.example.nutrizen.models.Meal
import kotlinx.coroutines.*

class MealAdapter(
    private var meals: List<Meal>,
    private val onMealClick: (Meal) -> Unit
) : RecyclerView.Adapter<MealAdapter.MealViewHolder>() {

    private val imageCache = mutableMapOf<String, android.graphics.Bitmap>()
    private val adapterScope = CoroutineScope(Dispatchers.Default + Job())

    class MealViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val mealImage: ImageView = view.findViewById(R.id.mealImage)
        val mealName: TextView = view.findViewById(R.id.mealName)
        var imageLoadJob: Job? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MealViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_meal, parent, false)
        return MealViewHolder(view)
    }

    override fun onBindViewHolder(holder: MealViewHolder, position: Int) {
        val meal = meals[position]
        holder.mealName.text = meal.name_ar

        holder.imageLoadJob?.cancel()

        if (meal.imageBase64.isNotEmpty()) {
            if (imageCache.containsKey(meal.imageBase64)) {
                holder.mealImage.setImageBitmap(imageCache[meal.imageBase64])
            } else {
                holder.mealImage.setImageResource(R.drawable.ic_launcher_foreground)

                holder.imageLoadJob = adapterScope.launch {
                    try {
                        val decodedString = Base64.decode(meal.imageBase64, Base64.DEFAULT)
                        val bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)

                        if (bitmap != null) {
                            val scaledBitmap = if (bitmap.width > 400 || bitmap.height > 400) {
                                android.graphics.Bitmap.createScaledBitmap(
                                    bitmap,
                                    (bitmap.width * 400 / maxOf(bitmap.width, bitmap.height)),
                                    (bitmap.height * 400 / maxOf(bitmap.width, bitmap.height)),
                                    true
                                )
                            } else bitmap

                            imageCache[meal.imageBase64] = scaledBitmap

                            withContext(Dispatchers.Main) {
                                holder.mealImage.setImageBitmap(scaledBitmap)
                            }
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            holder.mealImage.setImageResource(R.drawable.ic_launcher_foreground)
                        }
                    }
                }
            }
        } else {
            holder.mealImage.setImageResource(R.drawable.ic_launcher_foreground)
        }

        holder.itemView.setOnClickListener {
            onMealClick(meal)
        }
    }

    override fun getItemCount() = meals.size

    fun updateMeals(newMeals: List<Meal>) {
        val diffCallback = MealDiffCallback(meals, newMeals)
        val diffResult = DiffUtil.calculateDiff(diffCallback)
        meals = newMeals
        diffResult.dispatchUpdatesTo(this)
    }

    override fun onViewRecycled(holder: MealViewHolder) {
        super.onViewRecycled(holder)
        holder.imageLoadJob?.cancel()
    }

    private class MealDiffCallback(
        private val oldList: List<Meal>,
        private val newList: List<Meal>
    ) : DiffUtil.Callback() {
        override fun getOldListSize() = oldList.size
        override fun getNewListSize() = newList.size
        override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int) =
            oldList[oldItemPosition].id == newList[newItemPosition].id
        override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int) =
            oldList[oldItemPosition] == newList[newItemPosition]
    }
}