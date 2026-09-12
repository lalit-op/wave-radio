package com.example.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.io.IOException

class StationRepository(
    private val context: Context,
    private val stationDao: StationDao
) {
    private val _stations = MutableStateFlow<List<Station>>(emptyList())
    val stations: StateFlow<List<Station>> = _stations.asStateFlow()

    init {
        loadStationsFromAssets()
    }

    private fun loadStationsFromAssets() {
        try {
            val jsonString = context.assets.open("stations.json").bufferedReader().use { it.readText() }
            val jsonArray = JSONArray(jsonString)
            val parsedList = mutableListOf<Station>()
            for (i in 0 until jsonArray.length()) {
                val jsonObject = jsonArray.getJSONObject(i)
                parsedList.add(
                    Station(
                        id = jsonObject.optInt("id", i + 1),
                        name = jsonObject.getString("name"),
                        category = jsonObject.getString("category"),
                        url = jsonObject.getString("url"),
                        image = jsonObject.getString("image"),
                        location = jsonObject.optString("location", "Internet")
                    )
                )
            }
            _stations.value = parsedList
        } catch (e: IOException) {
            e.printStackTrace()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Reactive favorites flow mapped to Station objects
    val favoriteStations: Flow<List<Station>> = combine(
        stations,
        stationDao.getFavorites()
    ) { allStations, favoriteEntities ->
        val favIds = favoriteEntities.map { it.stationId }.toSet()
        allStations.filter { it.id in favIds }
    }

    // Reactive recently played flow mapped to Station objects
    val recentlyPlayedStations: Flow<List<Station>> = combine(
        stations,
        stationDao.getRecentlyPlayed()
    ) { allStations, recentEntities ->
        val recentIdToOrder = recentEntities.associate { it.stationId to it.playedAt }
        allStations.filter { it.id in recentIdToOrder.keys }
            .sortedByDescending { recentIdToOrder[it.id] }
    }

    fun isFavorite(stationId: Int): Flow<Boolean> {
        return stationDao.isFavorite(stationId)
    }

    suspend fun toggleFavorite(stationId: Int) {
        val existing = stationDao.getFavoriteById(stationId)
        if (existing != null) {
            stationDao.deleteFavorite(stationId)
        } else {
            stationDao.insertFavorite(FavoriteEntity(stationId))
        }
    }

    suspend fun addFavorite(stationId: Int) {
        stationDao.insertFavorite(FavoriteEntity(stationId))
    }

    suspend fun removeFavorite(stationId: Int) {
        stationDao.deleteFavorite(stationId)
    }

    suspend fun addRecent(stationId: Int) {
        stationDao.insertRecent(RecentEntity(stationId, System.currentTimeMillis()))
    }

    suspend fun clearHistory() {
        stationDao.clearRecent()
    }
}
