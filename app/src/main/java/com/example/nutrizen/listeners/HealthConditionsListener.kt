package com.example.nutrizen.listeners

import android.util.Log
import com.example.nutrizen.NutrizenApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class HealthConditionsListener {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var userListener: ListenerRegistration? = null
    private var onConditionsChangedCallback: ((List<String>) -> Unit)? = null

    // ابدأ الاستماع لتغييرات الحالات الصحية
    fun startListening(callback: (List<String>) -> Unit) {
        onConditionsChangedCallback = callback
        val user = auth.currentUser ?: return

        userListener?.remove()
        userListener = db.collection("users").document(user.uid)
            .addSnapshotListener { documentSnapshot, error ->
                if (error != null) {
                    Log.e("HealthConditionsListener", "خطأ في الاستماع للحالات الصحية: ${error.message}")
                    return@addSnapshotListener
                }

                if (documentSnapshot != null && documentSnapshot.exists()) {
                    val conditions = documentSnapshot.get("healthConditions") as? List<String> ?: emptyList()
                    val previousConditions = NutrizenApp.userHealthConditions

                    if (conditions != previousConditions) {
                        NutrizenApp.updateUserHealthConditions(conditions)
                        Log.d("HealthConditionsListener", "تم تحديث الحالات الصحية: من $previousConditions إلى $conditions")
                        onConditionsChangedCallback?.invoke(conditions)
                    }
                }
            }
    }

    // أيقف الاستماع
    fun stopListening() {
        userListener?.remove()
        userListener = null
        onConditionsChangedCallback = null
    }
}