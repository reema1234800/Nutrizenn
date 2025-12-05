package com.example.nutrizen.models

data class User(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val healthConditions: List<String> = emptyList(),
    val notificationsEnabled: Boolean = true,
    val points: Int = 0,
    val emailVerified: Boolean = false,
    val createdAt: Long = 0L
)