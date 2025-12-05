package com.example.nutrizen.activities

import android.app.AlertDialog
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.nutrizen.R
import com.google.firebase.auth.FirebaseAuth

class ForgotPasswordActivity : AppCompatActivity() {

    private lateinit var etEmail: EditText
    private lateinit var btnSend: Button
    private lateinit var btnBack: Button

    private val auth = FirebaseAuth.getInstance()
    private var loadingDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_forgot_password)

        initViews()
        setupButtons()
    }

    private fun initViews() {
        etEmail = findViewById(R.id.etEmail)
        btnSend = findViewById(R.id.btnSend)
        btnBack = findViewById(R.id.btnBack)
    }

    private fun setupButtons() {
        btnSend.setOnClickListener {
            if (validateEmail()) {
                sendPasswordResetLink()
            }
        }

        btnBack.setOnClickListener {
            finish()
        }
    }

    private fun validateEmail(): Boolean {
        val email = etEmail.text.toString().trim()

        if (email.isEmpty()) {
            Toast.makeText(this, "الرجاء إدخال البريد الالكتروني", Toast.LENGTH_SHORT).show()
            return false
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "البريد الالكتروني غير صحيح", Toast.LENGTH_SHORT).show()
            return false
        }

        return true
    }

    private fun showProgressDialog() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("جاري الإرسال")
        builder.setMessage("يرجى الانتظار...")
        builder.setCancelable(false)
        loadingDialog = builder.create()
        loadingDialog?.show()
    }

    private fun hideProgressDialog() {
        loadingDialog?.dismiss()
        loadingDialog = null
    }

    private fun sendPasswordResetLink() {
        val email = etEmail.text.toString().trim()

        showProgressDialog()
        btnSend.isEnabled = false

        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener {
                hideProgressDialog()
                Toast.makeText(
                    this,
                    "✓ تم إرسال رابط إعادة تعيين كلمة المرور\nتحقق من بريدك الالكتروني",
                    Toast.LENGTH_LONG
                ).show()
                etEmail.text.clear()
                etEmail.postDelayed({
                    finish()
                }, 2000)
            }
            .addOnFailureListener { e ->
                hideProgressDialog()

                val errorMessage = when {
                    e.message?.contains("user not found") == true ->
                        "هذا البريد الالكتروني غير مسجل"
                    e.message?.contains("network") == true ->
                        "خطأ في الاتصال بالإنترنت"
                    else -> "خطأ: ${e.message}"
                }

                Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show()
                btnSend.isEnabled = true
            }
    }
}