package com.example.nutrizen.models

data class RecordedMeal(
    val id: String = "",
    val name: String = "",
    val mealType: String = "",
    val calories: Int = 0,
    val protein: Int = 0,
    val carbs: Int = 0,
    val fats: Int = 0,
    val image: String = "",
    val recordedAt: Long = System.currentTimeMillis()
)