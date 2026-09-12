package com.example.data

data class Station(
    val id: Int,
    val name: String,
    val category: String,
    val url: String,
    val image: String,
    val location: String = "Internet"
)
