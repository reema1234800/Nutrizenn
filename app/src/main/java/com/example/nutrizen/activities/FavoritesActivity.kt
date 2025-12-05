package com.example.nutrizen.activities

import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.nutrizen.R
import com.example.nutrizen.adapters.FavoritesAdapter
import com.example.nutrizen.models.Recipe
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import com.google.firebase.auth.FirebaseAuth

class FavoritesActivity : AppCompatActivity() {

    private lateinit var favoritesRecyclerView: RecyclerView
    private lateinit var favoritesAdapter: FavoritesAdapter
    private lateinit var bottomNavigation: BottomNavigationView
    private lateinit var ivBack: ImageView
    private lateinit var tvNoFavorites: TextView

    private var favoriteRecipes = mutableListOf<Recipe>()

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var favoritesListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_favorites)

        initViews()
        setupRecyclerView()
        setupBottomNavigation()
        setupBackButton()
        loadFavoriteRecipes()
    }

    override fun onResume() {
        super.onResume()
        loadFavoriteRecipes()
    }

    private fun initViews() {
        favoritesRecyclerView = findViewById(R.id.favoritesRecyclerView)
        bottomNavigation = findViewById(R.id.bottomNavigation)
        ivBack = findViewById(R.id.ivBack)
        tvNoFavorites = findViewById(R.id.tvNoFavorites)
    }

    private fun setupRecyclerView() {
        favoritesAdapter = FavoritesAdapter(
            onRecipeClick = { recipe ->
                val intent = Intent(this, RecipeActivity::class.java)
                intent.putExtra("RECIPE_ID", recipe.id)
                startActivity(intent)
            },
            onRemoveClick = { recipe, position ->
                removeFromFavorites(recipe.id.toString(), position)
            }
        )
        favoritesRecyclerView.layoutManager = LinearLayoutManager(this)
        favoritesRecyclerView.adapter = favoritesAdapter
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

    private fun setupBackButton() {
        ivBack.setOnClickListener {
            finish()
        }
    }

    private fun loadFavoriteRecipes() {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            Toast.makeText(this, "يرجى تسجيل الدخول أولاً", Toast.LENGTH_SHORT).show()
            return
        }

        db.collection("favorites")
            .whereEqualTo("userId", currentUser.uid)
            .get(Source.CACHE)
            .addOnSuccessListener { cachedSnapshot ->
                if (!cachedSnapshot.isEmpty) {
                    processFavorites(cachedSnapshot.documents.map {
                        it.getString("recipeId")?.toIntOrNull()
                    }.filterNotNull())
                }
            }

        favoritesListener?.remove()
        favoritesListener = db.collection("favorites")
            .whereEqualTo("userId", currentUser.uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Toast.makeText(this, "خطأ في تحميل المفضلات", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                val recipeIds = mutableListOf<Int>()
                snapshot?.documents?.forEach { document ->
                    document.getString("recipeId")?.toIntOrNull()?.let { recipeIds.add(it) }
                }

                processFavorites(recipeIds)
            }
    }

    private fun processFavorites(recipeIds: List<Int>) {
        if (recipeIds.isEmpty()) {
            tvNoFavorites.visibility = android.view.View.VISIBLE
            favoritesRecyclerView.visibility = android.view.View.GONE
            favoriteRecipes.clear()
            favoritesAdapter.submitList(emptyList())
            return
        }

        tvNoFavorites.visibility = android.view.View.GONE
        favoritesRecyclerView.visibility = android.view.View.VISIBLE

        db.collection("recipes")
            .whereIn("id", recipeIds)
            .get(Source.CACHE)
            .addOnSuccessListener { cachedRecipes ->
                if (!cachedRecipes.isEmpty) {
                    updateRecipesList(cachedRecipes.documents.mapNotNull {
                        it.toObject(Recipe::class.java)
                    })
                }
            }

        db.collection("recipes")
            .whereIn("id", recipeIds)
            .get()
            .addOnSuccessListener { recipesSnapshot ->
                updateRecipesList(recipesSnapshot.documents.mapNotNull {
                    it.toObject(Recipe::class.java)
                })
            }
            .addOnFailureListener { error ->
                Toast.makeText(this, "خطأ: ${error.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateRecipesList(recipes: List<Recipe>) {
        favoriteRecipes.clear()
        favoriteRecipes.addAll(recipes)
        favoritesAdapter.submitList(favoriteRecipes.toList())
    }

    private fun removeFromFavorites(recipeId: String, position: Int) {
        val currentUser = auth.currentUser ?: return

        db.collection("favorites")
            .whereEqualTo("userId", currentUser.uid)
            .whereEqualTo("recipeId", recipeId)
            .get()
            .addOnSuccessListener { snapshot ->
                snapshot.documents.forEach { document ->
                    db.collection("favorites").document(document.id).delete()
                }
                val newList = favoriteRecipes.toMutableList()
                if (position < newList.size) {
                    newList.removeAt(position)
                    updateRecipesList(newList)
                }
                Toast.makeText(this, "تم حذف من المفضلة", Toast.LENGTH_SHORT).show()
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        favoritesListener?.remove()
    }
}