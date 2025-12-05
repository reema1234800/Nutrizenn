package com.example.nutrizen.activities

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.example.nutrizen.R
import com.google.firebase.auth.FirebaseAuth

class WelcomeActivity : AppCompatActivity() {

    private lateinit var btnRegister: Button
    private lateinit var btnLogin: Button

    private val auth = FirebaseAuth.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // استخدام WindowCompat فقط - الطريقة الحديثة 100%
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // لون الـ Status Bar
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            @Suppress("DEPRECATION")
            window.statusBarColor = getColor(R.color.black)
        }

        // لون الأيقونات: أبيض على خلفية سوداء
        WindowCompat.getInsetsController(window, window.decorView)?.isAppearanceLightStatusBars = false

        if (auth.currentUser != null) {
            navigateToHome()
            return
        }

        setContentView(R.layout.activity_welcome)

        initViews()
        setupButtons()
    }

    private fun initViews() {
        btnRegister = findViewById(R.id.btnRegister)
        btnLogin = findViewById(R.id.btnLogin)
    }

    private fun setupButtons() {
        btnRegister.setOnClickListener {
            val intent = Intent(this, RegisterActivity::class.java)
            startActivity(intent)
        }

        btnLogin.setOnClickListener {
            val intent = Intent(this, LoginActivity::class.java)
            startActivity(intent)
        }
    }

    private fun navigateToHome() {
        val intent = Intent(this, HomeActivity::class.java)
        startActivity(intent)
        finish()
    }
}