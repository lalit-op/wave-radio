package com.example.data

data class Station(
    val id: Int,
    val name: String,
    val slogan: String = "",
    val location: String = "India",
    val url: String,
    val logo: String,
    val color: String = "#00F0FF",
    val category: String,
    val isPopular: Boolean = false,
    val isTrending: Boolean = false,
    val isFavorite: Boolean = false,
    val image: String = logo // Backward compatibility
)
