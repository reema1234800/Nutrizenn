package com.example.nutrizen.models

data class Meal(
    val id: String = "",
    val name_ar: String = "",
    val name_en: String = "",
    val type: String = "",
    val calories: Int = 0,
    val protein: Int = 0,
    val carbs: Int = 0,
    val fats: Int = 0,
    val warnings: String = "",
    val imageBase64: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val createdBy: String = ""
)