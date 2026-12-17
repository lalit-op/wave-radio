package com.example.data

import android.content.Context
import android.util.Log
import com.example.StartupPerformanceTracker
import com.example.playback.StationHealthResult
import com.example.playback.StreamVerifier
import com.squareup.moshi.JsonReader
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
import okio.buffer
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream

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
    @Volatile
    private var latestAirEntries: List<AkashvaniEntry> = emptyList()

    // Persisted runtime verification/repair overrides keyed by station ID
    private val healthOverrides = HashMap<Int, CachedStationHealth>()
    // Verified logo-only overrides keyed by station ID (strictly isolated from stream URLs)
    private val logoOverrides = HashMap<Int, String>()

    private val _stations = MutableStateFlow<List<Station>>(emptyList())
    val stations: StateFlow<List<Station>> = _stations.asStateFlow()

    private val _isStationsLoaded = MutableStateFlow(false)
    val isStationsLoaded: StateFlow<Boolean> = _isStationsLoaded.asStateFlow()

    @Volatile
    private var stationsById: Map<Int, Station> = emptyMap()

    private val _diagnostics = MutableStateFlow(StationSyncDiagnostics())
    val diagnostics: StateFlow<StationSyncDiagnostics> = _diagnostics.asStateFlow()

    init {
        loadStationsAsyncOnInit()
    }

    private fun publishStations(list: List<Station>) {
        val index = HashMap<Int, Station>(list.size)
        for (station in list) {
            index[station.id] = station
        }
        stationsById = index
        _stations.value = list
    }

    /**
     * Priority 1 (Essential, off-main-thread, zero network):
     * Streams bundled stations.json via Moshi JsonReader (avoiding 1.1MB String + JSONObject DOM allocation),
     * merges local health overrides and locally cached Akashvani entries, and immediately marks essential
     * startup data ready so Home opens without waiting on any network response.
     */
    private fun loadStationsAsyncOnInit() {
        repoScope.launch {
            loadImportReportFromAssets()
            loadHealthCacheFromDisk()
            val parsed = loadBundledStationsFromAssets()
            bundledBaseStations = parsed
            publishStations(applyHealthOverrides(parsed))

            // Apply locally cached Akashvani entries immediately (zero network latency)
            val cachedAir = akashvaniSyncService.loadCachedStations()
            if (cachedAir.isNotEmpty()) {
                applyAkashvaniEntries(
                    entries = cachedAir,
                    syncedAt = akashvaniSyncService.getLastSyncTimestamp(),
                    error = null
                )
            }
            _isStationsLoaded.value = true
            StartupPerformanceTracker.markEssentialDataReady(_stations.value.size)

            // Defer diagnostics refresh until after essential stations are already published to UI
            refreshDiagnostics()
        }
    }

    /**
     * Priority 2 (Post-Home-interactive):
     * Triggers an Akashvani background refresh ONLY after Home is visible & interactive and ONLY
     * if the local cache is stale — guaranteeing zero network downloads during startup.
     */
    fun scheduleDeferredAkashvaniSyncIfStale() {
        repoScope.launch {
            if (isAkashvaniStale()) {
                syncAkashvani(force = false)
            }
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
            appContext.assets.open("stations.json").use { stream ->
                parseStationsFromStream(stream)
            }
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
        val logoSnap = synchronized(logoOverrides) { logoOverrides.toMap() }
        if (snapshot.isEmpty() && logoSnap.isEmpty()) return list
        return list.map { station ->
            val ov = snapshot[station.id]
            val logoOv = logoSnap[station.id]
            if (ov == null && logoOv == null) return@map station
            // STRICT RULE: Never override a dynamic Akashvani/AIR station URL with a cached or bundled URL
            val isAir = StationMerger.isAkashvaniStation(station)
            val usePromoted = ov != null && !isAir && !ov.promotedUrl.isNullOrBlank()
            val effectiveLogo = logoOv ?: station.logo
            station.copy(
                url = if (usePromoted) ov!!.promotedUrl!! else station.url,
                alternateUrls = if (usePromoted && ov?.alternateUrls != null) ov.alternateUrls else station.alternateUrls,
                logo = effectiveLogo,
                image = effectiveLogo,
                status = ov?.status ?: station.status,
                lastVerifiedAt = if (ov != null && ov.lastVerifiedAt > 0L) ov.lastVerifiedAt else station.lastVerifiedAt,
                lastStatusNote = if (ov != null && ov.lastStatusNote.isNotBlank()) ov.lastStatusNote else station.lastStatusNote
            )
        }
    }

    /**
     * Applies verified station logo updates WITHOUT modifying streaming URLs, EPG IDs,
     * dynamic AIR flags, favorites, or health verification states.
     */
    fun applyLogoOverrides(overrides: Map<Int, String>) {
        if (overrides.isEmpty()) return
        synchronized(logoOverrides) {
            logoOverrides.putAll(overrides)
        }
        val current = _stations.value
        if (current.isEmpty()) return
        var changed = false
        val updated = current.map { st ->
            val newLogo = overrides[st.id]
            if (newLogo != null && (st.logo != newLogo || st.image != newLogo)) {
                changed = true
                st.copy(logo = newLogo, image = newLogo)
            } else {
                st
            }
        }
        if (changed) {
            publishStations(updated)
        }
    }

    fun isAkashvaniStale(maxAgeMs: Long = AkashvaniSyncService.REFRESH_INTERVAL_MS): Boolean {
        return akashvaniSyncService.isCacheStale(maxAgeMs)
    }

    /**
     * Synchronizes dynamic All India Radio / Akashvani stations from GitHub.
     * Thread-safe via syncMutex; preserves valid cached stations on network failure.
     */
    suspend fun syncAkashvani(
        force: Boolean = false,
        maxCacheAgeMs: Long = AkashvaniSyncService.REFRESH_INTERVAL_MS
    ): AkashvaniSyncResult = syncMutex.withLock {
        _diagnostics.value = _diagnostics.value.copy(isSyncingAir = true, lastAirSyncError = null)
        try {
            val result = akashvaniSyncService.fetchLiveStations(force = force, maxCacheAgeMs = maxCacheAgeMs)
            if (result.entries.isNotEmpty()) {
                latestAirEntries = result.entries
                applyAkashvaniEntries(
                    entries = result.entries,
                    syncedAt = result.syncedAt,
                    httpStatusCode = result.httpStatusCode,
                    error = result.error
                )
            } else {
                _diagnostics.value = _diagnostics.value.copy(
                    isSyncingAir = false,
                    lastAirHttpCode = result.httpStatusCode,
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
                lastAirHttpCode = 0,
                lastAirSyncError = err
            )
            AkashvaniSyncResult(emptyList(), akashvaniSyncService.getLastSyncTimestamp(), false, 0, err)
        }
    }

    /**
     * Fetches the latest upstream Akashvani JSON (using a short 60s shared cache by default,
     * or forcing an immediate network fetch on playback retry) and resolves the exact current
     * stream_url returned by GitHub using unique EPG ID matching wherever available.
     */
    suspend fun ensureFreshAkashvaniForPlayback(
        station: Station,
        forceRefresh: Boolean = false
    ): Station {
        val syncResult = syncAkashvani(
            force = forceRefresh,
            maxCacheAgeMs = AkashvaniSyncService.PRE_PLAY_CACHE_TTL_MS
        )
        val mergedStation = getStationById(station.id) ?: station
        val entries = syncResult.entries.ifEmpty { latestAirEntries }
        val matchedEntry = StationMerger.findMatchingEntry(mergedStation, entries)

        val resolvedStation = if (matchedEntry != null) {
            val exactUrl = matchedEntry.streamUrl
            val updated = mergedStation.copy(
                url = exactUrl,
                epgId = matchedEntry.epgId.ifBlank { mergedStation.epgId },
                epgUrl = matchedEntry.epgUrl.ifBlank { mergedStation.epgUrl },
                isDynamicAir = true,
                formatHint = if (exactUrl.contains(".m3u8", ignoreCase = true)) "HLS" else mergedStation.formatHint
            )
            // Keep in-memory station list updated with exact GitHub URL
            val list = _stations.value.toMutableList()
            val idx = list.indexOfFirst { it.id == updated.id }
            if (idx >= 0) {
                list[idx] = updated
                publishStations(list)
            }
            updated
        } else {
            mergedStation
        }

        _diagnostics.value = _diagnostics.value.copy(
            lastFetchedAirStationName = resolvedStation.name,
            lastFetchedAirUrl = resolvedStation.url,
            lastFetchedAirEpgId = resolvedStation.epgId
        )
        return resolvedStation
    }

    fun recordPlaybackFailureDiagnostic(stationName: String, url: String, reason: String) {
        _diagnostics.value = _diagnostics.value.copy(
            lastPlaybackFailureStation = stationName,
            lastPlaybackFailureUrl = url,
            lastPlaybackFailureReason = reason,
            lastPlaybackFailureAt = System.currentTimeMillis()
        )
    }

    fun clearPlaybackFailureDiagnostic() {
        _diagnostics.value = _diagnostics.value.copy(
            lastPlaybackFailureReason = ""
        )
    }

    private fun applyAkashvaniEntries(
        entries: List<AkashvaniEntry>,
        syncedAt: Long,
        httpStatusCode: Int = 200,
        error: String?
    ) {
        latestAirEntries = entries
        val baseWithHealth = applyHealthOverrides(bundledBaseStations)
        val outcome = StationMerger.mergeAkashvaniIntoStations(baseWithHealth, entries)
        airMergedUpdatesCount = outcome.updatedExistingCount
        airRepairsCount = outcome.repairedCount
        airUpstreamTotalCount = entries.size
        // Keep the latest runtime verification status ONLY when verified after this sync,
        // and preserve any verified station logo overrides when dynamic AIR URLs change.
        val logoSnap = synchronized(logoOverrides) { logoOverrides.toMap() }
        val mergedWithLatestHealth = outcome.stations.map { st ->
            val ov = synchronized(healthOverrides) { healthOverrides[st.id] }
            val logoOv = logoSnap[st.id]
            var next = st
            if (ov != null && next.isDynamicAir && ov.lastVerifiedAt >= syncedAt && syncedAt > 0L) {
                next = next.copy(
                    status = ov.status,
                    lastVerifiedAt = ov.lastVerifiedAt,
                    lastStatusNote = ov.lastStatusNote
                )
            }
            if (logoOv != null && (next.logo != logoOv || next.image != logoOv)) {
                next = next.copy(logo = logoOv, image = logoOv)
            }
            next
        }
        publishStations(mergedWithLatestHealth)

        val sampleFetched = entries.firstOrNull()
        val keepFetchedUrl = _diagnostics.value.lastFetchedAirUrl.ifBlank { sampleFetched?.streamUrl.orEmpty() }
        val keepFetchedName = _diagnostics.value.lastFetchedAirStationName.ifBlank { sampleFetched?.name.orEmpty() }
        val keepFetchedEpg = _diagnostics.value.lastFetchedAirEpgId.ifBlank { sampleFetched?.epgId.orEmpty() }

        refreshDiagnostics(
            lastAirSyncAt = syncedAt,
            lastAirHttpCode = httpStatusCode,
            lastFetchedAirStationName = keepFetchedName,
            lastFetchedAirUrl = keepFetchedUrl,
            lastFetchedAirEpgId = keepFetchedEpg,
            isSyncingAir = false,
            lastAirSyncError = error
        )
    }

    fun getStationById(stationId: Int): Station? {
        val resolvedId = importReport.idRedirects[stationId] ?: stationId
        return stationsById[resolvedId] ?: _stations.value.firstOrNull { it.id == resolvedId }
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
        publishStations(nextList)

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
        lastAirHttpCode: Int = _diagnostics.value.lastAirHttpCode,
        lastFetchedAirStationName: String = _diagnostics.value.lastFetchedAirStationName,
        lastFetchedAirUrl: String = _diagnostics.value.lastFetchedAirUrl,
        lastFetchedAirEpgId: String = _diagnostics.value.lastFetchedAirEpgId,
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
            lastAirSyncError = lastAirSyncError,
            lastAirHttpCode = lastAirHttpCode,
            lastFetchedAirStationName = lastFetchedAirStationName,
            lastFetchedAirUrl = lastFetchedAirUrl,
            lastFetchedAirEpgId = lastFetchedAirEpgId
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

        private val STATION_FIELD_OPTIONS: JsonReader.Options = JsonReader.Options.of(
            "id",               // 0
            "name",             // 1
            "slogan",           // 2
            "location",         // 3
            "url",              // 4
            "logo",             // 5
            "image",            // 6
            "color",            // 7
            "category",         // 8
            "isPopular",        // 9
            "isTrending",       // 10
            "isFavorite",       // 11
            "language",         // 12
            "alternateUrls",    // 13
            "stableKey",        // 14
            "isDynamicAir",     // 15
            "epgId",            // 16
            "epgUrl",           // 17
            "formatHint",       // 18
            "source",           // 19
            "status",           // 20
            "lastVerifiedAt",   // 21
            "lastStatusNote"    // 22
        )

        /**
         * Streaming UTF-8 parser for bundled stations.json using Moshi's byte-level JsonReader.
         * Eliminates allocating the full 1.1MB JSON String + 1,650+ org.json.JSONObject maps during cold start.
         */
        fun parseStationsFromStream(inputStream: InputStream): List<Station> {
            val result = ArrayList<Station>(1700)
            JsonReader.of(inputStream.source().buffer()).use { reader ->
                reader.isLenient = true
                reader.beginArray()
                while (reader.hasNext()) {
                    reader.beginObject()
                    var id = 0
                    var name = ""
                    var slogan = ""
                    var location = "India"
                    var url = ""
                    var logo: String? = null
                    var image: String? = null
                    var color = "#00F0FF"
                    var category = ""
                    var isPopular = false
                    var isTrending = false
                    var isFavorite = false
                    var language = ""
                    var alternates: List<String> = emptyList()
                    var stableKey: String? = null
                    var isDynamicAir = false
                    var epgId = ""
                    var epgUrl = ""
                    var formatHint = ""
                    var source = "existing"
                    var statusWire = "UNVERIFIED"
                    var lastVerifiedAt = 0L
                    var lastStatusNote = ""

                    while (reader.hasNext()) {
                        val idx = reader.selectName(STATION_FIELD_OPTIONS)
                        if (idx == -1) {
                            reader.skipName()
                            reader.skipValue()
                            continue
                        }
                        if (reader.peek() == JsonReader.Token.NULL) {
                            reader.nextNull<Unit>()
                            continue
                        }
                        when (idx) {
                            0 -> id = reader.nextInt()
                            1 -> name = reader.nextString()
                            2 -> slogan = reader.nextString()
                            3 -> location = reader.nextString()
                            4 -> url = reader.nextString()
                            5 -> logo = reader.nextString()
                            6 -> image = reader.nextString()
                            7 -> color = reader.nextString()
                            8 -> category = reader.nextString()
                            9 -> isPopular = reader.nextBoolean()
                            10 -> isTrending = reader.nextBoolean()
                            11 -> isFavorite = reader.nextBoolean()
                            12 -> language = reader.nextString()
                            13 -> {
                                val list = ArrayList<String>(2)
                                reader.beginArray()
                                while (reader.hasNext()) {
                                    if (reader.peek() == JsonReader.Token.NULL) {
                                        reader.nextNull<Unit>()
                                    } else {
                                        val alt = reader.nextString().trim()
                                        if (alt.isNotBlank()) list.add(alt)
                                    }
                                }
                                reader.endArray()
                                alternates = if (list.isEmpty()) emptyList() else list
                            }
                            14 -> stableKey = reader.nextString()
                            15 -> isDynamicAir = reader.nextBoolean()
                            16 -> epgId = reader.nextString()
                            17 -> epgUrl = reader.nextString()
                            18 -> formatHint = reader.nextString()
                            19 -> source = reader.nextString()
                            20 -> statusWire = reader.nextString()
                            21 -> lastVerifiedAt = reader.nextLong()
                            22 -> lastStatusNote = reader.nextString()
                        }
                    }
                    reader.endObject()

                    val resolvedLogo = logo ?: image ?: ""
                    result.add(
                        Station(
                            id = id,
                            name = name,
                            slogan = slogan,
                            location = location,
                            url = url,
                            logo = resolvedLogo,
                            color = color,
                            category = category,
                            isPopular = isPopular,
                            isTrending = isTrending,
                            isFavorite = isFavorite,
                            image = resolvedLogo,
                            language = language,
                            alternateUrls = alternates,
                            stableKey = stableKey ?: "existing:$id",
                            isDynamicAir = isDynamicAir,
                            epgId = epgId,
                            epgUrl = epgUrl,
                            formatHint = formatHint,
                            source = source,
                            status = StreamStatus.fromWire(statusWire),
                            lastVerifiedAt = lastVerifiedAt,
                            lastStatusNote = lastStatusNote
                        )
                    )
                }
                reader.endArray()
            }
            return result
        }
    }
}
