package com.example.nutrizen.models

data class MealRating(
    val id: String = "",
    val mealId: String = "",
    val userId: String = "",
    val rating: Int = 0,
    val symptoms: List<String> = emptyList(),
    val notes: String = "",
    val ratedAt: Long = System.currentTimeMillis()
)