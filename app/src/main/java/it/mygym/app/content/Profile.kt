package it.mygym.app.content

import kotlinx.serialization.Serializable

@Serializable
data class UserProfile(
    val name: String = "Fabio",
    val male: Boolean = true,
    val birthYear: Int = 1994,
    val heightCm: Int = 168,
    val weightKg: Double = 70.0,
    val waistCm: Int? = null,
    val trainingDays: Int = 3,
    val weightUpdatedAt: Long = 0,
)
