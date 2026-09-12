package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StationDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun getFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE stationId = :stationId")
    suspend fun getFavoriteById(stationId: Int): FavoriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(fav: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE stationId = :stationId")
    suspend fun deleteFavorite(stationId: Int)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE stationId = :stationId)")
    fun isFavorite(stationId: Int): Flow<Boolean>

    @Query("SELECT * FROM recently_played ORDER BY playedAt DESC LIMIT 10")
    fun getRecentlyPlayed(): Flow<List<RecentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecent(rec: RecentEntity)

    @Query("DELETE FROM recently_played WHERE stationId = :stationId")
    suspend fun deleteRecent(stationId: Int)

    @Query("DELETE FROM recently_played")
    suspend fun clearRecent()
}
