package com.example.data

import android.content.Context
import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class AkashvaniEntry(
    val stableKey: String,
    val name: String,
    val streamUrl: String,
    val state: String,
    val language: String,
    val epgUrl: String,
    val epgId: String
)

data class AkashvaniSyncResult(
    val entries: List<AkashvaniEntry>,
    val syncedAt: Long,
    val fromNetwork: Boolean,
    val httpStatusCode: Int = 0,
    val error: String? = null
)

/**
 * Dedicated Akashvani / All India Radio runtime synchronization service.
 * Fetches the live machine-readable JSON directly from GitHub:
 * https://raw.githubusercontent.com/codito/akashvani/master/stations.json
 *
 * Uses a short shared cache (PRE_PLAY_CACHE_TTL_MS = 60s) before playing any AIR station
 * to avoid excessive requests while keeping URLs fresh, and supports force-refresh on playback failure.
 * Stores the last valid download locally as a fallback and never overwrites valid cache
 * with empty or invalid responses.
 */
class AkashvaniSyncService(
    context: Context,
    private val httpClient: OkHttpClient = defaultClient()
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cacheFile = File(appContext.filesDir, CACHE_FILE_NAME)

    @Volatile
    private var memoryCacheEntries: List<AkashvaniEntry> = emptyList()

    @Volatile
    private var memoryCacheSyncedAt: Long = 0L

    fun getLastSyncTimestamp(): Long {
        val memTs = memoryCacheSyncedAt
        return if (memTs > 0L) memTs else prefs.getLong(KEY_LAST_SYNC_MS, 0L)
    }

    fun isCacheStale(maxAgeMs: Long = REFRESH_INTERVAL_MS): Boolean {
        val last = getLastSyncTimestamp()
        val hasData = memoryCacheEntries.isNotEmpty() || cacheFile.exists()
        if (last <= 0L || !hasData) return true
        return (System.currentTimeMillis() - last) >= maxAgeMs
    }

    fun getLatestCachedEntries(): List<AkashvaniEntry> = memoryCacheEntries

    suspend fun loadCachedStations(): List<AkashvaniEntry> = withContext(Dispatchers.IO) {
        if (memoryCacheEntries.isNotEmpty()) return@withContext memoryCacheEntries
        try {
            if (!cacheFile.exists()) return@withContext emptyList()
            val raw = cacheFile.readText(Charsets.UTF_8)
            val parsed = parseAkashvaniJson(raw)
            if (parsed.isNotEmpty()) {
                memoryCacheEntries = parsed
                memoryCacheSyncedAt = prefs.getLong(KEY_LAST_SYNC_MS, 0L)
            }
            parsed
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load cached Akashvani stations: ${e.message}")
            emptyList()
        }
    }

    suspend fun fetchLiveStations(
        force: Boolean = false,
        maxCacheAgeMs: Long = REFRESH_INTERVAL_MS
    ): AkashvaniSyncResult = withContext(Dispatchers.IO) {
        if (!force && !isCacheStale(maxCacheAgeMs)) {
            val cached = loadCachedStations()
            if (cached.isNotEmpty()) {
                return@withContext AkashvaniSyncResult(
                    entries = cached,
                    syncedAt = getLastSyncTimestamp(),
                    fromNetwork = false,
                    httpStatusCode = 200,
                    error = null
                )
            }
        }

        try {
            val request = Request.Builder()
                .url(UPSTREAM_STATIONS_JSON_URL)
                .header("User-Agent", "WaveRadio/2.0 (Android; AkashvaniSync)")
                .header("Accept", "application/json")
                .cacheControl(CacheControl.FORCE_NETWORK)
                .build()

            httpClient.newCall(request).execute().use { response ->
                val code = response.code
                if (!response.isSuccessful) {
                    val err = "HTTP $code ${response.message.ifBlank { "error" }} fetching Akashvani feed"
                    Log.w(TAG, err)
                    return@withContext fallbackToCache(err, httpStatusCode = code)
                }
                val body = response.body?.string().orEmpty()
                val parsed = parseAkashvaniJson(body)
                if (parsed.isEmpty()) {
                    val err = "HTTP $code returned empty or invalid Akashvani JSON"
                    Log.w(TAG, err)
                    return@withContext fallbackToCache(err, httpStatusCode = code)
                }

                // Atomic write: never overwrite valid cache with empty/invalid data
                val tmpFile = File(appContext.filesDir, "$CACHE_FILE_NAME.tmp")
                tmpFile.writeText(body, Charsets.UTF_8)
                if (!tmpFile.renameTo(cacheFile)) {
                    cacheFile.writeText(body, Charsets.UTF_8)
                    tmpFile.delete()
                }
                val now = System.currentTimeMillis()
                memoryCacheEntries = parsed
                memoryCacheSyncedAt = now
                prefs.edit().putLong(KEY_LAST_SYNC_MS, now).apply()

                Log.i(TAG, "Synced ${parsed.size} live Akashvani stations from GitHub (HTTP $code)")
                AkashvaniSyncResult(
                    entries = parsed,
                    syncedAt = now,
                    fromNetwork = true,
                    httpStatusCode = code,
                    error = null
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Network error during Akashvani sync"
            Log.w(TAG, "Akashvani sync failed: $err")
            fallbackToCache(err, httpStatusCode = 0)
        }
    }

    private suspend fun fallbackToCache(error: String, httpStatusCode: Int): AkashvaniSyncResult {
        val cached = loadCachedStations()
        return AkashvaniSyncResult(
            entries = cached,
            syncedAt = getLastSyncTimestamp(),
            fromNetwork = false,
            httpStatusCode = httpStatusCode,
            error = error
        )
    }

    companion object {
        private const val TAG = "AkashvaniSync"
        private const val PREFS_NAME = "wavecast_akashvani_sync"
        private const val KEY_LAST_SYNC_MS = "last_akashvani_sync_ms"
        private const val CACHE_FILE_NAME = "akashvani_stations_cache.json"

        const val PRE_PLAY_CACHE_TTL_MS = 60L * 1000L // 60s short shared pre-playback cache
        const val REFRESH_INTERVAL_MS = 15L * 60L * 1000L // 15 minutes periodic refresh
        const val UPSTREAM_STATIONS_JSON_URL =
            "https://raw.githubusercontent.com/codito/akashvani/master/stations.json"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        private val moshiListAdapter by lazy {
            val moshi = Moshi.Builder().build()
            val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
            val listType = Types.newParameterizedType(List::class.java, mapType)
            moshi.adapter<List<Map<String, Any?>>>(listType)
        }

        /**
         * Pure parser for the upstream codito/akashvani stations.json schema:
         * [{ "name": "...", "stream_url": "...", "state": "...", "language": "...", "epg_url": "...", "epg_id": "..." }]
         * Strictly validates audio stream URLs and rejects ordinary HTML/GitHub pages.
         */
        fun parseAkashvaniJson(rawJson: String): List<AkashvaniEntry> {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty() || !trimmed.startsWith("[")) return emptyList()

            val items = try {
                moshiListAdapter.fromJson(trimmed) ?: return emptyList()
            } catch (_: Exception) {
                return emptyList()
            }

            val results = mutableListOf<AkashvaniEntry>()
            val seenKeys = HashSet<String>()

            for (obj in items) {
                val name = (obj["name"] as? String).orEmpty().trim()
                val streamUrl = (obj["stream_url"] as? String).orEmpty().trim()
                if (name.isBlank() || !isValidAudioStreamUrl(streamUrl)) continue

                val state = (obj["state"] as? String).orEmpty().trim().ifBlank { "NATIONAL" }
                val language = (obj["language"] as? String).orEmpty().trim()
                val epgUrl = (obj["epg_url"] as? String).orEmpty().trim()
                val epgIdRaw = obj["epg_id"]
                val epgId = when (epgIdRaw) {
                    is String -> epgIdRaw.trim()
                    is Number -> epgIdRaw.toLong().toString()
                    else -> ""
                }

                val stableKey = if (epgId.isNotBlank()) {
                    "akashvani:epg:$epgId"
                } else {
                    "akashvani:${StationMerger.normalizeKey(state)}:${StationMerger.normalizeKey(name)}"
                }

                if (seenKeys.add(stableKey)) {
                    results.add(
                        AkashvaniEntry(
                            stableKey = stableKey,
                            name = name,
                            streamUrl = streamUrl,
                            state = state,
                            language = language,
                            epgUrl = epgUrl,
                            epgId = epgId
                        )
                    )
                }
            }
            return results
        }

        fun isValidAudioStreamUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (!trimmed.startsWith("http://", ignoreCase = true) &&
                !trimmed.startsWith("https://", ignoreCase = true)
            ) {
                return false
            }
            val lower = trimmed.lowercase()
            // Never use GitHub README or ordinary HTML web pages as audio playback URLs
            if (lower.contains("github.com/") && !lower.contains("raw.githubusercontent.com")) {
                return false
            }
            if ((lower.endsWith(".md") || lower.endsWith(".html") || lower.endsWith(".htm")) &&
                !lower.contains(".m3u8") && !lower.contains(".mp3") && !lower.contains(".aac")
            ) {
                return false
            }
            return true
        }
    }
}
