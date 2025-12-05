package com.example.nutrizen.activities

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.nutrizen.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class RegisterActivity : AppCompatActivity() {

    private lateinit var etName: EditText
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var etHealthConditions: EditText
    private lateinit var cbNotifications: CheckBox
    private lateinit var btnContinue: Button
    private lateinit var btnBack: Button

    private val selectedConditions = mutableListOf<String>()
    private val healthConditions = arrayOf(
        "GERD (الارتجاع المريئي)",
        "Gastritis (التهاب المعدة)",
        "IBS (القولون العصبي)",
        "Ulcerative Colitis (التهاب القولون التقرحي)",
        "Crohn’s Disease (مرض كرون)",
        "Celiac Disease (حساسية الغلوتين)",
        "Lactose Intolerance (عدم تحمّل اللاكتوز)",
        "Pancreatitis (التهاب البنكرياس)"
    )

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private var loadingDialog: AlertDialog? = null
    private val TAG = "RegisterActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        initViews()
        setupButtons()
        testFirebaseConnection()
    }

    private fun initViews() {
        etName = findViewById(R.id.etName)
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        etHealthConditions = findViewById(R.id.etHealthConditions)
        cbNotifications = findViewById(R.id.cbNotifications)
        btnContinue = findViewById(R.id.btnContinue)
        btnBack = findViewById(R.id.btnBack)
    }

    private fun setupButtons() {
        etHealthConditions.setOnClickListener {
            showHealthConditionsDialog()
        }

        btnContinue.setOnClickListener {
            if (validateInputs()) {
                registerUser()
            }
        }

        btnBack.setOnClickListener {
            finish()
        }
    }

    private fun testFirebaseConnection() {
        Log.d(TAG, "🔍 اختبار الاتصال بـ Firebase...")

        db.collection("test").document("connection")
            .get()
            .addOnSuccessListener {
                Log.d(TAG, "✅ الاتصال بـ Firestore: نجح")
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "⚠️ تحذير الاتصال: ${e.message}")
                Log.d(TAG, "📱 الوضع: سيعمل offline بينما تنتظر الاتصال")
            }
    }

    private fun showHealthConditionsDialog() {
        val checkedItems = BooleanArray(healthConditions.size) { index ->
            selectedConditions.contains(healthConditions[index])
        }

        AlertDialog.Builder(this)
            .setTitle("اختر حالتك الصحية")
            .setMultiChoiceItems(healthConditions, checkedItems) { _, which, isChecked ->
                if (isChecked) {
                    selectedConditions.add(healthConditions[which])
                } else {
                    selectedConditions.remove(healthConditions[which])
                }
            }
            .setPositiveButton("تم") { dialog, _ ->
                dialog.dismiss()
                updateHealthConditionsField()
            }
            .setNegativeButton("إلغاء") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun updateHealthConditionsField() {
        etHealthConditions.setText(selectedConditions.joinToString(", "))
    }

    private fun validateInputs(): Boolean {
        val name = etName.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString().trim()

        if (name.isEmpty()) {
            Toast.makeText(this, "الرجاء إدخال اسمك", Toast.LENGTH_SHORT).show()
            return false
        }

        if (email.isEmpty()) {
            Toast.makeText(this, "الرجاء إدخال بريدك الإلكتروني", Toast.LENGTH_SHORT).show()
            return false
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "البريد الإلكتروني غير صحيح", Toast.LENGTH_SHORT).show()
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

        if (selectedConditions.isEmpty()) {
            Toast.makeText(this, "الرجاء اختيار الحالة الصحية", Toast.LENGTH_SHORT).show()
            return false
        }

        return true
    }

    private fun showProgressDialog() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("جاري التسجيل")
        builder.setMessage("يرجى الانتظار...")
        builder.setCancelable(false)
        loadingDialog = builder.create()
        loadingDialog?.show()
    }

    private fun hideProgressDialog() {
        loadingDialog?.dismiss()
        loadingDialog = null
    }

    private fun registerUser() {
        val name = etName.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString().trim()

        Log.d(TAG, "🚀 بدء التسجيل: $email")
        showProgressDialog()
        btnContinue.isEnabled = false

        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { authResult ->
                Log.d(TAG, "✅ تم إنشاء الحساب في Authentication")
                val userId = authResult.user?.uid

                if (userId == null) {
                    Log.e(TAG, "❌ خطأ: لم يتم الحصول على معرف المستخدم")
                    hideProgressDialog()
                    Toast.makeText(this, "خطأ: لم يتم الحصول على معرف المستخدم", Toast.LENGTH_SHORT).show()
                    btnContinue.isEnabled = true
                    return@addOnSuccessListener
                }

                Log.d(TAG, "💾 حفظ بيانات المستخدم: $userId")
                saveUserData(userId, name, email)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ خطأ في الحساب: ${e.message}")
                hideProgressDialog()

                val errorMessage = when {
                    e.message?.contains("email address is already in use") == true ->
                        "هذا البريد الإلكتروني مسجل من قبل"
                    e.message?.contains("password is invalid") == true ->
                        "كلمة المرور ضعيفة جداً"
                    e.message?.contains("not a valid email address") == true ->
                        "البريد الإلكتروني غير صحيح"
                    e.message?.contains("Unable to resolve host") == true ->
                        "❌ لا يوجد اتصال بالإنترنت\n\nحاول:\n1. تفعيل الإنترنت في المحاكي\n2. أو استخدم جهاز حقيقي"
                    else -> "❌ خطأ في التسجيل: ${e.message}"
                }

                Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show()
                btnContinue.isEnabled = true
            }
    }

    private fun saveUserData(userId: String, name: String, email: String) {
        val userData = mapOf(
            "id" to userId,
            "name" to name,
            "email" to email,
            "healthConditions" to selectedConditions,
            "notificationsEnabled" to cbNotifications.isChecked,
            "points" to 0,
            "emailVerified" to false,
            "createdAt" to System.currentTimeMillis()
        )

        Log.d(TAG, "📤 إرسال البيانات إلى Firestore...")
        db.collection("users").document(userId).set(userData)
            .addOnSuccessListener {
                Log.d(TAG, "✅ تم حفظ البيانات بنجاح في Firestore")
                hideProgressDialog()
                showSuccessDialog(email)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ خطأ في حفظ البيانات: ${e.message}")
                hideProgressDialog()

                val errorMsg = if (e.message?.contains("Unable to resolve host") == true) {
                    "❌ لا يوجد اتصال بالإنترنت\n\nتم حفظ الحساب محلياً\nسيتم المزامنة عند الاتصال"
                } else {
                    "❌ خطأ في حفظ البيانات: ${e.message}"
                }

                Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show()
                btnContinue.isEnabled = true
            }
    }

    private fun showSuccessDialog(email: String) {
        AlertDialog.Builder(this)
            .setTitle("✅ تم إنشاء حسابك بنجاح")
            .setMessage("البريد: $email\n\nيمكنك الآن تسجيل الدخول")
            .setPositiveButton("متابعة") { dialog, _ ->
                dialog.dismiss()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            .setCancelable(false)
            .show()
    }
}