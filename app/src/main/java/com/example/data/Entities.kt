package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val stationId: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recently_played")
data class RecentEntity(
    @PrimaryKey val stationId: Int,
    val playedAt: Long = System.currentTimeMillis()
)
