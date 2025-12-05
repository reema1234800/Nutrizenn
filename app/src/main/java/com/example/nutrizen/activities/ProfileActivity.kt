package com.example.nutrizen.activities

import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.example.nutrizen.R
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source

class ProfileActivity : AppCompatActivity() {

    private lateinit var tvUserName: TextView
    private lateinit var itemHistory: LinearLayout
    private lateinit var itemFavorites: LinearLayout
    private lateinit var itemSettings: LinearLayout
    private lateinit var itemLogout: LinearLayout
    private lateinit var bottomNavigation: BottomNavigationView

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    private var userListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            @Suppress("DEPRECATION")
            window.statusBarColor = getColor(R.color.black)
        }

        WindowCompat.getInsetsController(window, window.decorView)?.isAppearanceLightStatusBars = false

        setContentView(R.layout.activity_profile)

        initViews()
        setupMenuItems()
        setupBottomNavigation()
        loadUserData()
    }

    private fun initViews() {
        tvUserName = findViewById(R.id.tvUserName)
        itemHistory = findViewById(R.id.itemHistory)
        itemFavorites = findViewById(R.id.itemFavorites)
        itemSettings = findViewById(R.id.itemSettings)
        itemLogout = findViewById(R.id.itemLogout)
        bottomNavigation = findViewById(R.id.bottomNavigation)
    }

    private fun setupMenuItems() {
        itemHistory.setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }

        itemFavorites.setOnClickListener {
            startActivity(Intent(this, FavoritesActivity::class.java))
        }

        itemSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        itemLogout.setOnClickListener {
            showLogoutConfirmation()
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
                    true
                }
                R.id.nav_profile -> true
                else -> false
            }
        }
    }

    private fun loadUserData() {
        val user = auth.currentUser ?: return

        db.collection("users").document(user.uid)
            .get(Source.CACHE)
            .addOnSuccessListener { cachedDoc ->
                if (cachedDoc.exists()) {
                    val name = cachedDoc.getString("name") ?: "مستخدم"
                    tvUserName.text = name
                }
            }

        userListener?.remove()
        userListener = db.collection("users").document(user.uid)
            .addSnapshotListener { documentSnapshot, error ->
                if (error != null) {
                    Toast.makeText(this, "خطأ في تحميل البيانات", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                if (documentSnapshot != null && documentSnapshot.exists()) {
                    val name = documentSnapshot.getString("name") ?: "مستخدم"
                    tvUserName.text = name
                }
            }
    }

    private fun showLogoutConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("تسجيل الخروج")
            .setMessage("هل تريد تسجيل الخروج من التطبيق؟")
            .setPositiveButton("نعم") { dialog, _ ->
                dialog.dismiss()
                logout()
            }
            .setNegativeButton("لا") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun logout() {
        try {
            auth.signOut()
            Toast.makeText(this, "تم تسجيل الخروج بنجاح", Toast.LENGTH_SHORT).show()

            val intent = Intent(this, WelcomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        } catch (e: Exception) {
            Toast.makeText(this, "خطأ في تسجيل الخروج: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        userListener?.remove()
    }
}