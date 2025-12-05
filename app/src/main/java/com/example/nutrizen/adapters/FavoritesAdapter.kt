package com.example.nutrizen.adapters

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.nutrizen.R
import com.example.nutrizen.models.Recipe
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.*

class FavoritesAdapter(
    private val onRecipeClick: (Recipe) -> Unit,
    private val onRemoveClick: (Recipe, Int) -> Unit
) : ListAdapter<Recipe, FavoritesAdapter.RecipeViewHolder>(RecipeDiffCallback()) {

    private val adapterScope = CoroutineScope(Dispatchers.Default + Job())
    private val imageCache = mutableMapOf<String, Bitmap>()
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    inner class RecipeViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val mealImage: ImageView = itemView.findViewById(R.id.mealImage)
        private val mealName: TextView = itemView.findViewById(R.id.mealName)
        private val btnRemove: Button = itemView.findViewById(R.id.btnRemove)
        private var loadingJob: Job? = null

        fun bind(recipe: Recipe, position: Int) {
            mealName.text = recipe.name

            loadingJob?.cancel()

            if (recipe.image.isNotEmpty()) {
                if (imageCache.containsKey(recipe.image)) {
                    mealImage.setImageBitmap(imageCache[recipe.image])
                } else {
                    mealImage.setImageResource(R.drawable.ic_launcher_foreground)

                    loadingJob = adapterScope.launch {
                        try {
                            val decodedBytes = Base64.decode(recipe.image, Base64.DEFAULT)
                            var bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)

                            if (bitmap != null && (bitmap.width > 1000 || bitmap.height > 1000)) {
                                bitmap = scaleBitmap(bitmap, 800)
                            }

                            if (bitmap != null) {
                                imageCache[recipe.image] = bitmap
                                withContext(Dispatchers.Main) {
                                    mealImage.setImageBitmap(bitmap)
                                }
                            }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) {
                                mealImage.setImageResource(R.drawable.ic_launcher_foreground)
                            }
                        }
                    }
                }
            } else {
                mealImage.setImageResource(R.drawable.ic_launcher_foreground)
            }

            itemView.setOnClickListener {
                onRecipeClick(recipe)
            }

            btnRemove.setOnClickListener {
                onRemoveClick(recipe, position)
            }
        }

        private fun scaleBitmap(bitmap: Bitmap, maxSize: Int): Bitmap {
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

            return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
        }

        fun cancelLoading() {
            loadingJob?.cancel()
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecipeViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_favorite, parent, false)
        return RecipeViewHolder(view)
    }

    override fun onBindViewHolder(holder: RecipeViewHolder, position: Int) {
        holder.bind(getItem(position), position)
    }

    override fun onViewRecycled(holder: RecipeViewHolder) {
        super.onViewRecycled(holder)
        holder.cancelLoading()
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
        adapterScope.cancel()
    }

    class RecipeDiffCallback : DiffUtil.ItemCallback<Recipe>() {
        override fun areItemsTheSame(oldItem: Recipe, newItem: Recipe): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Recipe, newItem: Recipe): Boolean {
            return oldItem == newItem
        }
    }
}