package com.example.nutrizen.activities

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.nutrizen.R
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : AppCompatActivity() {

    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var tvForgotPassword: TextView
    private lateinit var btnLogin: Button
    private lateinit var btnBack: Button

    private val auth = FirebaseAuth.getInstance()
    private var loadingDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        initViews()
        setupButtons()
    }

    private fun initViews() {
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        tvForgotPassword = findViewById(R.id.tvForgotPassword)
        btnLogin = findViewById(R.id.btnLogin)
        btnBack = findViewById(R.id.btnBack)
    }

    private fun setupButtons() {
        btnLogin.setOnClickListener {
            if (validateInputs()) {
                loginUser()
            }
        }

        btnBack.setOnClickListener {
            finish()
        }

        tvForgotPassword.setOnClickListener {
            val intent = Intent(this, ForgotPasswordActivity::class.java)
            startActivity(intent)
        }
    }

    private fun validateInputs(): Boolean {
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString().trim()

        if (email.isEmpty()) {
            Toast.makeText(this, "الرجاء إدخال البريد الالكتروني", Toast.LENGTH_SHORT).show()
            return false
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "البريد الالكتروني غير صحيح", Toast.LENGTH_SHORT).show()
            return false
        }

        if (password.isEmpty()) {
            Toast.makeText(this, "الرجاء إدخال كلمة المرور", Toast.LENGTH_SHORT).show()
            return false
        }

        if (password.length < 6) {
            Toast.makeText(this, "كلمة المرور يجب أن تكون 6 أحرف على الأقل", Toast.LENGTH_SHORT).show()
            return false
        }

        return true
    }

    private fun showProgressDialog() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("جاري تسجيل الدخول")
        builder.setMessage("يرجى الانتظار...")
        builder.setCancelable(false)
        loadingDialog = builder.create()
        loadingDialog?.show()
    }

    private fun hideProgressDialog() {
        loadingDialog?.dismiss()
        loadingDialog = null
    }

    private fun loginUser() {
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString().trim()

        showProgressDialog()
        btnLogin.isEnabled = false

        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener {
                auth.currentUser?.reload()?.addOnSuccessListener {
                    if (auth.currentUser?.isEmailVerified == true) {
                        hideProgressDialog()
                        Toast.makeText(this, "تم تسجيل الدخول بنجاح ✓", Toast.LENGTH_SHORT).show()
                        val intent = Intent(this, SplashActivity::class.java)
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        startActivity(intent)
                        finish()
                    } else {
                        hideProgressDialog()
                        Toast.makeText(
                            this,
                            "يرجى التحقق من بريدك الالكتروني أولاً\nتحقق من رسالة البريد الواردة",
                            Toast.LENGTH_LONG
                        ).show()

                        auth.currentUser?.sendEmailVerification()
                            ?.addOnSuccessListener {
                                Toast.makeText(this, "تم إرسال بريد التحقق مرة أخرى", Toast.LENGTH_SHORT).show()
                            }

                        btnLogin.isEnabled = true
                    }
                }?.addOnFailureListener { e ->
                    hideProgressDialog()
                    Toast.makeText(this, "خطأ في التحقق: ${e.message}", Toast.LENGTH_LONG).show()
                    btnLogin.isEnabled = true
                }
            }
            .addOnFailureListener { e ->
                hideProgressDialog()

                val errorMessage = when {
                    e.message?.contains("user not found") == true ->
                        "المستخدم غير موجود"
                    e.message?.contains("wrong password") == true ->
                        "كلمة المرور خاطئة"
                    e.message?.contains("not a valid email") == true ->
                        "البريد الالكتروني غير صحيح"
                    else -> "خطأ: ${e.message}"
                }

                Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show()
                btnLogin.isEnabled = true
            }
    }
}