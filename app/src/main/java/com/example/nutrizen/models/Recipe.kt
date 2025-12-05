package com.example.nutrizen.models

data class Recipe(
    val id: Int = 0,
    val name: String = "",
    val meal_type: String = "", // "سناك" - "عشاء" - "غداء" - "فطور"
    val ingredients: String = "",
    val preparation_method: String = "",
    val suitable_condition: String = "",
    val calories: Int = 0,
    val protein: Int = 0,
    val carbs: Int = 0,
    val fats: Int = 0,
    val image: String = "", // base64 jpg
    val allergens: String = ""
)
