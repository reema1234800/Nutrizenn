package com.example.nutrizen.models

data class Favorite(
    val id: String = "",
    val userId: String = "",
    val mealId: String = "",
    val addedAt: Long = System.currentTimeMillis()
)