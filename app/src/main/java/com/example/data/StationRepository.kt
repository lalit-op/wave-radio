package com.example.data

import android.content.Context
import android.util.Log
import com.example.playback.StationHealthResult
import com.example.playback.StreamVerifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

class StationRepository(
    private val context: Context,
    private val stationDao: StationDao,
    val akashvaniSyncService: AkashvaniSyncService = AkashvaniSyncService(context),
    val streamVerifier: StreamVerifier = StreamVerifier()
) {
    private val appContext = context.applicationContext
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val verifyMutex = Mutex()
    private val healthCacheFile = File(appContext.filesDir, "station_health_cache.json")

    private var importReport: ImportReport = ImportReport()
    private var bundledBaseStations: List<Station> = emptyList()
    private var runtimeRepairsCount: Int = 0
    private var airRepairsCount: Int = 0
    private var airMergedUpdatesCount: Int = 0
    private var airUpstreamTotalCount: Int = 0

    // Persisted runtime verification/repair overrides keyed by station ID
    private val healthOverrides = HashMap<Int, CachedStationHealth>()

    private val _stations = MutableStateFlow<List<Station>>(emptyList())
    val stations: StateFlow<List<Station>> = _stations.asStateFlow()

    private val _diagnostics = MutableStateFlow(StationSyncDiagnostics())
    val diagnostics: StateFlow<StationSyncDiagnostics> = _diagnostics.asStateFlow()

    init {
        loadStationsSyncOnInit()
    }

    private fun loadStationsSyncOnInit() {
        loadImportReportFromAssets()
        loadHealthCacheFromDisk()
        val parsed = loadBundledStationsFromAssets()
        bundledBaseStations = parsed
        _stations.value = applyHealthOverrides(parsed)
        refreshDiagnostics()

        // Overlay cached Akashvani stations immediately on IO thread, then sync live from GitHub
        repoScope.launch {
            val cachedAir = akashvaniSyncService.loadCachedStations()
            if (cachedAir.isNotEmpty()) {
                applyAkashvaniEntries(
                    entries = cachedAir,
                    syncedAt = akashvaniSyncService.getLastSyncTimestamp(),
                    error = null
                )
            }
            syncAkashvani(force = false)
        }
    }

    private fun loadImportReportFromAssets() {
        try {
            val raw = appContext.assets.open("import_report.json").bufferedReader().use { it.readText() }
            val obj = JSONObject(raw)
            val redirectsObj = obj.optJSONObject("idRedirects")
            val redirects = HashMap<Int, Int>()
            if (redirectsObj != null) {
                val keys = redirectsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val fromId = k.toIntOrNull()
                    val toId = redirectsObj.optInt(k, -1)
                    if (fromId != null && toId > 0) {
                        redirects[fromId] = toId
                    }
                }
            }
            importReport = ImportReport(
                totalUniqueBundled = obj.optInt("totalUniqueBundled", 0),
                existingRetained = obj.optInt("existingRetained", 0),
                newlyImported = obj.optInt("newlyImported", 0),
                duplicatesMerged = obj.optInt("duplicatesMerged", 0),
                brokenUrlsRepaired = obj.optInt("brokenUrlsRepaired", 0),
                verifiedAtImport = obj.optInt("verifiedAtImport", 0),
                unverifiedAtImport = obj.optInt("unverifiedAtImport", 0),
                temporarilyUnavailableAtImport = obj.optInt("temporarilyUnavailableAtImport", 0),
                dynamicAirCandidatesBundled = obj.optInt("dynamicAirCandidatesBundled", 0),
                idRedirects = redirects,
                generatedAt = obj.optLong("generatedAt", 0L)
            )
        } catch (e: Exception) {
            Log.d(TAG, "Import report not loaded: ${e.message}")
        }
    }

    private fun loadBundledStationsFromAssets(): List<Station> {
        return try {
            val jsonString = appContext.assets.open("stations.json").bufferedReader().use { it.readText() }
            val jsonArray = JSONArray(jsonString)
            val parsedList = ArrayList<Station>(jsonArray.length())
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val logo = obj.optString("logo", obj.optString("image", ""))
                val altArray = obj.optJSONArray("alternateUrls")
                val alternates = mutableListOf<String>()
                if (altArray != null) {
                    for (j in 0 until altArray.length()) {
                        val altUrl = altArray.optString(j, "").trim()
                        if (altUrl.isNotBlank()) alternates.add(altUrl)
                    }
                }
                parsedList.add(
                    Station(
                        id = obj.getInt("id"),
                        name = obj.getString("name"),
                        slogan = obj.optString("slogan", ""),
                        location = obj.optString("location", "India"),
                        url = obj.getString("url"),
                        logo = logo,
                        color = obj.optString("color", "#00F0FF"),
                        category = obj.getString("category"),
                        isPopular = obj.optBoolean("isPopular", false),
                        isTrending = obj.optBoolean("isTrending", false),
                        isFavorite = obj.optBoolean("isFavorite", false),
                        image = logo,
                        language = obj.optString("language", ""),
                        alternateUrls = alternates,
                        stableKey = obj.optString("stableKey", "existing:${obj.getInt("id")}"),
                        isDynamicAir = obj.optBoolean("isDynamicAir", false),
                        epgId = obj.optString("epgId", ""),
                        epgUrl = obj.optString("epgUrl", ""),
                        formatHint = obj.optString("formatHint", ""),
                        source = obj.optString("source", "existing"),
                        status = StreamStatus.fromWire(obj.optString("status", "UNVERIFIED")),
                        lastVerifiedAt = obj.optLong("lastVerifiedAt", 0L),
                        lastStatusNote = obj.optString("lastStatusNote", "")
                    )
                )
            }
            parsedList
        } catch (e: IOException) {
            Log.e(TAG, "Error loading stations.json: ${e.message}")
            emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing stations.json: ${e.message}")
            emptyList()
        }
    }

    private fun loadHealthCacheFromDisk() {
        try {
            if (!healthCacheFile.exists()) return
            val obj = JSONObject(healthCacheFile.readText(Charsets.UTF_8))
            runtimeRepairsCount = obj.optInt("runtimeRepairsCount", 0)
            val entriesObj = obj.optJSONObject("entries") ?: return
            val keys = entriesObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val sid = key.toIntOrNull() ?: continue
                val entry = entriesObj.optJSONObject(key) ?: continue
                val alts = mutableListOf<String>()
                val altArr = entry.optJSONArray("alternateUrls")
                if (altArr != null) {
                    for (i in 0 until altArr.length()) {
                        val u = altArr.optString(i, "").trim()
                        if (u.isNotBlank()) alts.add(u)
                    }
                }
                healthOverrides[sid] = CachedStationHealth(
                    status = StreamStatus.fromWire(entry.optString("status", "UNVERIFIED")),
                    lastVerifiedAt = entry.optLong("lastVerifiedAt", 0L),
                    lastStatusNote = entry.optString("lastStatusNote", ""),
                    promotedUrl = entry.optString("promotedUrl", "").takeIf { it.isNotBlank() },
                    alternateUrls = if (altArr != null) alts else null
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Ignoring unreadable station health cache: ${e.message}")
        }
    }

    private fun persistHealthCacheToDisk() {
        repoScope.launch {
            try {
                val root = JSONObject()
                root.put("runtimeRepairsCount", runtimeRepairsCount)
                val entriesObj = JSONObject()
                val snapshot = synchronized(healthOverrides) { healthOverrides.toMap() }
                for ((sid, health) in snapshot) {
                    val item = JSONObject().apply {
                        put("status", health.status.name)
                        put("lastVerifiedAt", health.lastVerifiedAt)
                        put("lastStatusNote", health.lastStatusNote)
                        if (!health.promotedUrl.isNullOrBlank()) {
                            put("promotedUrl", health.promotedUrl)
                        }
                        if (health.alternateUrls != null) {
                            put("alternateUrls", JSONArray(health.alternateUrls))
                        }
                    }
                    entriesObj.put(sid.toString(), item)
                }
                root.put("entries", entriesObj)
                val tmp = File(appContext.filesDir, "station_health_cache.json.tmp")
                tmp.writeText(root.toString(), Charsets.UTF_8)
                if (!tmp.renameTo(healthCacheFile)) {
                    healthCacheFile.writeText(root.toString(), Charsets.UTF_8)
                    tmp.delete()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to persist health cache: ${e.message}")
            }
        }
    }

    private fun applyHealthOverrides(list: List<Station>): List<Station> {
        val snapshot = synchronized(healthOverrides) { healthOverrides.toMap() }
        if (snapshot.isEmpty()) return list
        return list.map { station ->
            val ov = snapshot[station.id] ?: return@map station
            // Never override a freshly updated Akashvani URL with an older cached URL
            val usePromoted = !station.isDynamicAir && !ov.promotedUrl.isNullOrBlank()
            station.copy(
                url = if (usePromoted) ov.promotedUrl!! else station.url,
                alternateUrls = if (usePromoted && ov.alternateUrls != null) ov.alternateUrls else station.alternateUrls,
                status = ov.status,
                lastVerifiedAt = if (ov.lastVerifiedAt > 0L) ov.lastVerifiedAt else station.lastVerifiedAt,
                lastStatusNote = ov.lastStatusNote.ifBlank { station.lastStatusNote }
            )
        }
    }

    fun isAkashvaniStale(maxAgeMs: Long = AkashvaniSyncService.REFRESH_INTERVAL_MS): Boolean {
        return akashvaniSyncService.isCacheStale(maxAgeMs)
    }

    /**
     * Synchronizes dynamic All India Radio / Akashvani stations from GitHub.
     * Thread-safe via syncMutex; preserves valid cached stations on network failure.
     */
    suspend fun syncAkashvani(force: Boolean = false): AkashvaniSyncResult = syncMutex.withLock {
        _diagnostics.value = _diagnostics.value.copy(isSyncingAir = true, lastAirSyncError = null)
        try {
            val result = akashvaniSyncService.fetchLiveStations(force = force)
            if (result.entries.isNotEmpty()) {
                applyAkashvaniEntries(result.entries, result.syncedAt, result.error)
            } else {
                _diagnostics.value = _diagnostics.value.copy(
                    isSyncingAir = false,
                    lastAirSyncError = result.error
                )
            }
            result
        } catch (e: CancellationException) {
            _diagnostics.value = _diagnostics.value.copy(isSyncingAir = false)
            throw e
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Akashvani sync failed"
            _diagnostics.value = _diagnostics.value.copy(
                isSyncingAir = false,
                lastAirSyncError = err
            )
            AkashvaniSyncResult(emptyList(), akashvaniSyncService.getLastSyncTimestamp(), false, err)
        }
    }

    private fun applyAkashvaniEntries(
        entries: List<AkashvaniEntry>,
        syncedAt: Long,
        error: String?
    ) {
        val baseWithHealth = applyHealthOverrides(bundledBaseStations)
        val outcome = StationMerger.mergeAkashvaniIntoStations(baseWithHealth, entries)
        airMergedUpdatesCount = outcome.updatedExistingCount
        airRepairsCount = outcome.repairedCount
        airUpstreamTotalCount = entries.size
        // Keep the latest runtime repairs + Akashvani URL repairs
        val mergedWithLatestHealth = outcome.stations.map { st ->
            val ov = synchronized(healthOverrides) { healthOverrides[st.id] }
            if (ov != null && st.isDynamicAir && ov.lastVerifiedAt >= syncedAt && syncedAt > 0L) {
                st.copy(
                    status = ov.status,
                    lastVerifiedAt = ov.lastVerifiedAt,
                    lastStatusNote = ov.lastStatusNote
                )
            } else {
                st
            }
        }
        _stations.value = mergedWithLatestHealth
        refreshDiagnostics(
            lastAirSyncAt = syncedAt,
            isSyncingAir = false,
            lastAirSyncError = error
        )
    }

    fun getStationById(stationId: Int): Station? {
        val resolvedId = importReport.idRedirects[stationId] ?: stationId
        return _stations.value.firstOrNull { it.id == resolvedId }
    }

    suspend fun resolvePlayableUrl(url: String): String = streamVerifier.resolvePlayableUrl(url)

    fun updateStationStatus(
        stationId: Int,
        status: StreamStatus,
        note: String,
        verifiedAt: Long? = null,
        promotedUrl: String? = null,
        updatedAlternates: List<String>? = null,
        repaired: Boolean = false
    ) {
        val currentList = _stations.value
        val idx = currentList.indexOfFirst { it.id == stationId }
        if (idx == -1) return

        val old = currentList[idx]
        val ts = verifiedAt ?: if (status == StreamStatus.VERIFIED_WORKING) System.currentTimeMillis() else old.lastVerifiedAt
        val updated = old.copy(
            url = promotedUrl?.takeIf { it.isNotBlank() } ?: old.url,
            alternateUrls = updatedAlternates ?: old.alternateUrls,
            status = status,
            lastVerifiedAt = ts,
            lastStatusNote = note
        )

        val nextList = currentList.toMutableList()
        nextList[idx] = updated
        _stations.value = nextList

        if (repaired) {
            runtimeRepairsCount++
        }

        if (status != StreamStatus.CONNECTING) {
            synchronized(healthOverrides) {
                healthOverrides[stationId] = CachedStationHealth(
                    status = status,
                    lastVerifiedAt = ts,
                    lastStatusNote = note,
                    promotedUrl = promotedUrl,
                    alternateUrls = updatedAlternates
                )
            }
            persistHealthCacheToDisk()
        }
        refreshDiagnostics()
    }

    /**
     * Runs controlled, bounded real stream verification on a batch of unverified or
     * temporarily unavailable stations so the user can check stream health on demand
     * without simultaneously opening hundreds of connections.
     */
    suspend fun runBatchVerification(batchSize: Int = 25): Int = withContext(Dispatchers.IO) {
        if (!verifyMutex.tryLock()) return@withContext 0
        try {
            val all = _stations.value
            val candidates = (
                all.filter { it.status == StreamStatus.UNVERIFIED && it.isDynamicAir } +
                    all.filter { it.status == StreamStatus.UNVERIFIED && !it.isDynamicAir } +
                    all.filter { it.status == StreamStatus.TEMPORARILY_UNAVAILABLE }
                ).distinctBy { it.id }.take(batchSize)

            if (candidates.isEmpty()) {
                _diagnostics.value = _diagnostics.value.copy(
                    isVerifyingBatch = false,
                    verificationProgressText = "All stations verified"
                )
                return@withContext 0
            }

            _diagnostics.value = _diagnostics.value.copy(
                isVerifyingBatch = true,
                verificationProgressText = "Checking 0/${candidates.size} streams..."
            )

            var verifiedNow = 0
            streamVerifier.verifyBatch(candidates) { result: StationHealthResult, done, total ->
                if (result.status == StreamStatus.VERIFIED_WORKING) verifiedNow++
                updateStationStatus(
                    stationId = result.stationId,
                    status = result.status,
                    note = result.note,
                    verifiedAt = if (result.status == StreamStatus.VERIFIED_WORKING) result.checkedAt else null,
                    promotedUrl = if (result.repaired) result.bestUrl else null,
                    updatedAlternates = if (result.repaired) result.updatedAlternates else null,
                    repaired = result.repaired
                )
                _diagnostics.value = _diagnostics.value.copy(
                    isVerifyingBatch = done < total,
                    verificationProgressText = if (done < total) {
                        "Checking $done/$total streams..."
                    } else {
                        "Checked $total streams ($verifiedNow verified)"
                    }
                )
            }
            verifiedNow
        } finally {
            _diagnostics.value = _diagnostics.value.copy(isVerifyingBatch = false)
            verifyMutex.unlock()
        }
    }

    private fun refreshDiagnostics(
        lastAirSyncAt: Long = _diagnostics.value.lastAirSyncAt.takeIf { it > 0L }
            ?: akashvaniSyncService.getLastSyncTimestamp(),
        isSyncingAir: Boolean = _diagnostics.value.isSyncingAir,
        lastAirSyncError: String? = _diagnostics.value.lastAirSyncError
    ) {
        val list = _stations.value
        val verifiedCount = list.count { it.status == StreamStatus.VERIFIED_WORKING }
        val unverifiedCount = list.count { it.status == StreamStatus.UNVERIFIED }
        val unavailableCount = list.count {
            it.status == StreamStatus.TEMPORARILY_UNAVAILABLE ||
                it.status == StreamStatus.PLAYBACK_FAILED ||
                it.status == StreamStatus.UNSUPPORTED
        }
        val dynamicAirCount = list.count { it.isDynamicAir }
        val existingCount = list.count { it.source == "existing" }
        val newlyImportedCount = list.count { it.source == "master_import" || it.source == "akashvani" }

        _diagnostics.value = _diagnostics.value.copy(
            totalUniqueStations = list.size,
            existingRetained = existingCount,
            newlyImported = newlyImportedCount,
            duplicatesMerged = importReport.duplicatesMerged + airMergedUpdatesCount,
            brokenUrlsRepaired = importReport.brokenUrlsRepaired + runtimeRepairsCount + airRepairsCount,
            dynamicAirStations = dynamicAirCount,
            verifiedWorkingStations = verifiedCount,
            unverifiedStations = unverifiedCount,
            temporarilyUnavailableStations = unavailableCount,
            lastAirSyncAt = lastAirSyncAt,
            airUpstreamCount = airUpstreamTotalCount,
            isSyncingAir = isSyncingAir,
            lastAirSyncError = lastAirSyncError
        )
    }

    // Reactive favorites flow mapped to Station objects (preserves redirected legacy favorite IDs!)
    val favoriteStations: Flow<List<Station>> = combine(
        stations,
        stationDao.getFavorites()
    ) { allStations, favoriteEntities ->
        val favIds = favoriteEntities.map { entity ->
            importReport.idRedirects[entity.stationId] ?: entity.stationId
        }.toSet()
        allStations.filter { it.id in favIds }.map { it.copy(isFavorite = true) }
    }

    // Reactive recently played flow mapped to Station objects
    val recentlyPlayedStations: Flow<List<Station>> = combine(
        stations,
        stationDao.getRecentlyPlayed()
    ) { allStations, recentEntities ->
        val recentIdToOrder = HashMap<Int, Long>()
        for (entity in recentEntities) {
            val resolved = importReport.idRedirects[entity.stationId] ?: entity.stationId
            val prev = recentIdToOrder[resolved] ?: 0L
            if (entity.playedAt > prev) recentIdToOrder[resolved] = entity.playedAt
        }
        allStations.filter { it.id in recentIdToOrder.keys }
            .sortedByDescending { recentIdToOrder[it.id] }
    }

    fun isFavorite(stationId: Int): Flow<Boolean> {
        val resolved = importReport.idRedirects[stationId] ?: stationId
        return stationDao.isFavorite(resolved)
    }

    suspend fun toggleFavorite(stationId: Int) {
        val resolved = importReport.idRedirects[stationId] ?: stationId
        val existing = stationDao.getFavoriteById(resolved)
        if (existing != null) {
            stationDao.deleteFavorite(resolved)
        } else {
            stationDao.insertFavorite(FavoriteEntity(resolved))
        }
    }

    suspend fun addFavorite(stationId: Int) {
        val resolved = importReport.idRedirects[stationId] ?: stationId
        stationDao.insertFavorite(FavoriteEntity(resolved))
    }

    suspend fun removeFavorite(stationId: Int) {
        val resolved = importReport.idRedirects[stationId] ?: stationId
        stationDao.deleteFavorite(resolved)
    }

    suspend fun addRecent(stationId: Int) {
        val resolved = importReport.idRedirects[stationId] ?: stationId
        stationDao.insertRecent(RecentEntity(resolved, System.currentTimeMillis()))
    }

    suspend fun clearHistory() {
        stationDao.clearRecent()
    }

    private data class CachedStationHealth(
        val status: StreamStatus,
        val lastVerifiedAt: Long,
        val lastStatusNote: String,
        val promotedUrl: String? = null,
        val alternateUrls: List<String>? = null
    )

    companion object {
        private const val TAG = "StationRepository"
    }
}
