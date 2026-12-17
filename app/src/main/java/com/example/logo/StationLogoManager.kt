package com.example.logo

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import com.example.data.Station
import com.example.data.StationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Intelligent Station Logo Manager orchestrating:
 * - Instant local audit of all stations (identifying missing, broken, mismatched/placeholder logos)
 * - Automatic assignment of official Akashvani / Vividh Bharati / FM Rainbow / FM Gold logos
 * - Bounded-concurrency logo discovery & real image validation (max 3 simultaneous fetches)
 * - Persistent local logo cache (never repeatedly re-downloading verified logos)
 * - Lazy on-scroll resolution for visible stations needing repair
 * - Strict isolation: ONLY updates station.logo / station.image, NEVER modifies stream URLs,
 *   Akashvani sync state, favorites, or the Radio Health Scanner.
 */
class StationLogoManager(
    context: Context,
    private val repository: StationRepository,
    private val validator: LogoValidator = LogoValidator(),
    private val discoveryService: LogoDiscoveryService = LogoDiscoveryService(validator)
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cacheFile = File(appContext.filesDir, CACHE_FILE_NAME)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Strict concurrency cap so logo fetching never starves playback, AIR sync, or health scanner
    private val fetchSemaphore = Semaphore(MAX_CONCURRENT_LOGO_FETCHES)
    private val records = ConcurrentHashMap<Int, StationLogoRecord>()
    private val lazyInFlight = ConcurrentHashMap.newKeySet<Int>()
    private val applyingOwnOverrides = AtomicBoolean(false)
    @Volatile
    private var lastAuditedStationCount: Int = -1

    private var batchJob: Job? = null
    private var settings = LogoManagerSettings(
        autoLogoUpdates = prefs.getBoolean(KEY_AUTO_UPDATES, true),
        wifiOnlyDownloads = prefs.getBoolean(KEY_WIFI_ONLY, false)
    )
    private var lastRunAt: Long = prefs.getLong(KEY_LAST_RUN_AT, 0L)

    private val _state = MutableStateFlow(LogoManagerDashboardState(settings = settings, lastRunAt = lastRunAt))
    val state: StateFlow<LogoManagerDashboardState> = _state.asStateFlow()

    init {
        loadCacheFromDisk()
        scope.launch {
            repository.stations.collect { stations ->
                if (stations.isEmpty()) return@collect
                if (applyingOwnOverrides.get()) return@collect
                if (stations.size != lastAuditedStationCount || records.isEmpty()) {
                    lastAuditedStationCount = stations.size
                    auditAndApplyCachedLogos(stations)
                }
            }
        }
    }

    /**
     * Audits every station in memory, applies persisted verified logos + official Akashvani logos
     * for blank/mismatched AIR channels, and updates dashboard counts immediately.
     */
    private fun auditAndApplyCachedLogos(stations: List<Station>) {
        val auditMap = LogoAuditor.auditAllStations(stations)
        val pendingLogoOverrides = HashMap<Int, String>()
        var cacheDirty = false

        for (station in stations) {
            val existingRec = records[station.id]
            val audit = auditMap[station.id] ?: LogoAuditResult(station.id, LogoStatus.MISSING)

            if (existingRec != null) {
                // Keep previously verified/repaired authentic logo when dynamic AIR sync refreshes station URL
                if (existingRec.status.isHealthyAuthentic() && existingRec.resolvedLogoUrl.isNotBlank()) {
                    if (!station.logo.equals(existingRec.resolvedLogoUrl, ignoreCase = true)) {
                        pendingLogoOverrides[station.id] = existingRec.resolvedLogoUrl
                    }
                    continue
                }
                if (existingRec.status == LogoStatus.FALLBACK_ARTWORK && station.logo.isNotBlank()) {
                    // Ensure fallback-marked station with a known mismatched URL does not show wrong logo
                    if (audit.status == LogoStatus.MISMATCHED_PLACEHOLDER || audit.status == LogoStatus.BROKEN) {
                        pendingLogoOverrides[station.id] = ""
                    }
                    continue
                }
            }

            // No prior cached decision -> apply deterministic audit classification
            when (audit.status) {
                LogoStatus.VERIFIED_OFFICIAL -> {
                    records[station.id] = StationLogoRecord(
                        stationId = station.id,
                        resolvedLogoUrl = station.logo.trim(),
                        status = LogoStatus.VERIFIED_OFFICIAL,
                        source = if (AkashvaniLogoCatalog.isAirStation(station)) {
                            LogoSource.AKASHVANI_OFFICIAL
                        } else {
                            LogoSource.EXISTING_VERIFIED
                        },
                        attribution = "Existing verified station logo",
                        lastCheckedAt = System.currentTimeMillis()
                    )
                }
                LogoStatus.MISSING, LogoStatus.BROKEN, LogoStatus.MISMATCHED_PLACEHOLDER -> {
                    if (AkashvaniLogoCatalog.isAirStation(station)) {
                        // Immediately upgrade missing/mismatched AIR logos to official Vividh Bharati /
                        // FM Rainbow / FM Gold / Akashvani official artwork (still eligible for regional upgrade!)
                        val officialUrl = AkashvaniLogoCatalog.officialNetworkLogoFor(station.name)
                        val brandLabel = AkashvaniLogoCatalog.detectSubBrand(station.name).label
                        records[station.id] = StationLogoRecord(
                            stationId = station.id,
                            resolvedLogoUrl = officialUrl,
                            status = LogoStatus.REPAIRED,
                            source = LogoSource.AKASHVANI_OFFICIAL,
                            attribution = "Official $brandLabel / Prasar Bharati",
                            lastCheckedAt = System.currentTimeMillis()
                        )
                        pendingLogoOverrides[station.id] = officialUrl
                        cacheDirty = true
                    } else {
                        // Record exact issue & strip mismatched wrong artwork (e.g., radiomirchi.webp on non-Mirchi station)
                        // so UI displays clean generated initials fallback instead of another station's logo!
                        records[station.id] = StationLogoRecord(
                            stationId = station.id,
                            resolvedLogoUrl = "",
                            status = audit.status,
                            source = LogoSource.GENERATED_FALLBACK,
                            attribution = "Pending authentic logo discovery",
                            failureReason = audit.reason,
                            lastCheckedAt = 0L
                        )
                        if (audit.status == LogoStatus.MISMATCHED_PLACEHOLDER || audit.status == LogoStatus.BROKEN) {
                            pendingLogoOverrides[station.id] = ""
                        }
                    }
                }
                else -> Unit
            }
        }

        if (pendingLogoOverrides.isNotEmpty()) {
            applyOverridesSafely(pendingLogoOverrides)
        }
        if (cacheDirty) {
            persistCacheToDisk()
        }
        publishState(repository.stations.value.ifEmpty { stations })
    }

    private fun applyOverridesSafely(overrides: Map<Int, String>) {
        applyingOwnOverrides.set(true)
        try {
            repository.applyLogoOverrides(overrides)
        } finally {
            applyingOwnOverrides.set(false)
        }
    }

    /**
     * Triggered gently when a station card with missing/broken/mismatched logo scrolls into view.
     * Respects Automatic Logo Updates & Wi-Fi Only settings, deduplicates in-flight requests,
     * and enforces bounded concurrency via fetchSemaphore.
     */
    fun requestLazyLogoResolve(station: Station) {
        if (!settings.autoLogoUpdates) return
        if (!canUseNetworkForLogos()) return

        val rec = records[station.id]
        val needsWork = rec == null || rec.status.needsRepair()
        if (!needsWork) return
        if (!lazyInFlight.add(station.id)) return

        scope.launch {
            try {
                fetchSemaphore.withPermit {
                    if (!canUseNetworkForLogos()) return@withPermit
                    resolveSingleStation(station, validateExistingFirst = false)
                }
            } catch (_: CancellationException) {
                throw CancellationException()
            } catch (e: Exception) {
                Log.w(TAG, "Lazy logo resolve failed for ${station.name}: ${e.message}")
            } finally {
                lazyInFlight.remove(station.id)
                publishState(repository.stations.value)
            }
        }
    }

    /**
     * Called by StationLogoImage if Coil fails to decode a station's displayed image URL at runtime.
     * Marks it BROKEN and triggers automatic repair if enabled.
     */
    fun reportRuntimeLogoLoadFailure(station: Station, failedUrl: String) {
        val currentRec = records[station.id]
        if (currentRec?.status == LogoStatus.FALLBACK_ARTWORK) return
        if (currentRec?.status == LogoStatus.BROKEN && currentRec.resolvedLogoUrl.isBlank()) return

        records[station.id] = StationLogoRecord(
            stationId = station.id,
            resolvedLogoUrl = "",
            status = LogoStatus.BROKEN,
            source = LogoSource.GENERATED_FALLBACK,
            failureReason = "Runtime image decode/load failed for $failedUrl",
            lastCheckedAt = System.currentTimeMillis()
        )
        publishState(repository.stations.value)

        if (settings.autoLogoUpdates && canUseNetworkForLogos()) {
            requestLazyLogoResolve(station)
        }
    }

    fun getRecordForStation(stationId: Int): StationLogoRecord? = records[stationId]

    // ==================== Settings Actions ====================

    fun scanMissingLogos() {
        startBatchOperation(
            modeLabel = "Scanning Missing Logos",
            validateExistingFirst = false
        ) { station, rec ->
            rec == null || rec.status == LogoStatus.MISSING || rec.status == LogoStatus.FALLBACK_ARTWORK
        }
    }

    fun repairBrokenLogos() {
        startBatchOperation(
            modeLabel = "Repairing Broken & Mismatched Logos",
            validateExistingFirst = true
        ) { _, rec ->
            rec == null || rec.status == LogoStatus.BROKEN ||
                rec.status == LogoStatus.MISMATCHED_PLACEHOLDER ||
                rec.status == LogoStatus.MISSING ||
                rec.status == LogoStatus.FALLBACK_ARTWORK
        }
    }

    fun refreshAllLogos() {
        startBatchOperation(
            modeLabel = "Refreshing & Validating All Logos",
            validateExistingFirst = true
        ) { _, _ -> true }
    }

    fun stopActiveTask() {
        batchJob?.cancel()
        batchJob = null
        publishState(
            stations = repository.stations.value,
            isScanning = false,
            banner = "Logo scan stopped"
        )
    }

    fun setAutoLogoUpdates(enabled: Boolean) {
        settings = settings.copy(autoLogoUpdates = enabled)
        prefs.edit().putBoolean(KEY_AUTO_UPDATES, enabled).apply()
        publishState(
            stations = repository.stations.value,
            banner = if (enabled) "Automatic logo updates enabled" else "Automatic logo updates paused"
        )
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        settings = settings.copy(wifiOnlyDownloads = enabled)
        prefs.edit().putBoolean(KEY_WIFI_ONLY, enabled).apply()
        publishState(
            stations = repository.stations.value,
            banner = if (enabled) "Logo downloads restricted to Wi-Fi" else "Logo downloads allowed on all networks"
        )
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clearImageCache() {
        scope.launch {
            try {
                val loader = Coil.imageLoader(appContext)
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
                val cacheDir = File(appContext.cacheDir, "station_logos_cache")
                if (cacheDir.exists()) {
                    cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error clearing Coil cache: ${e.message}")
            }
            publishState(
                stations = repository.stations.value,
                banner = "Image memory & disk cache cleared"
            )
        }
    }

    private fun startBatchOperation(
        modeLabel: String,
        validateExistingFirst: Boolean,
        predicate: (Station, StationLogoRecord?) -> Boolean
    ) {
        if (!isNetworkConnected()) {
            publishState(repository.stations.value, isScanning = false, banner = "Offline — connect to internet to fetch logos")
            return
        }
        if (settings.wifiOnlyDownloads && !isOnWifi()) {
            publishState(repository.stations.value, isScanning = false, banner = "Wi-Fi Only Downloads enabled — connect to Wi-Fi")
            return
        }

        batchJob?.cancel()
        val allStations = repository.stations.value
        val targets = allStations.filter { st -> predicate(st, records[st.id]) }

        if (targets.isEmpty()) {
            publishState(
                stations = allStations,
                isScanning = false,
                banner = "All matching stations already have verified logos"
            )
            return
        }

        val completed = AtomicInteger(0)
        val total = targets.size
        publishState(
            stations = allStations,
            isScanning = true,
            modeLabel = modeLabel,
            progressDone = 0,
            progressTotal = total,
            banner = "$modeLabel (0/$total)..."
        )

        batchJob = scope.launch {
            try {
                val jobs = targets.map { station ->
                    async {
                        fetchSemaphore.withPermit {
                            if (!canUseNetworkForLogos()) {
                                throw CancellationException("Network constraint changed")
                            }
                            resolveSingleStation(station, validateExistingFirst = validateExistingFirst)
                            val done = completed.incrementAndGet()
                            if (done % 3 == 0 || done == total) {
                                publishState(
                                    stations = repository.stations.value,
                                    isScanning = true,
                                    modeLabel = modeLabel,
                                    progressDone = done,
                                    progressTotal = total,
                                    currentName = station.name,
                                    banner = "$modeLabel ($done/$total)"
                                )
                            }
                            if (done % 15 == 0) {
                                persistCacheToDisk()
                            }
                        }
                    }
                }
                jobs.awaitAll()
                lastRunAt = System.currentTimeMillis()
                prefs.edit().putLong(KEY_LAST_RUN_AT, lastRunAt).apply()
                persistCacheToDisk()
                publishState(
                    stations = repository.stations.value,
                    isScanning = false,
                    progressDone = total,
                    progressTotal = total,
                    banner = "$modeLabel complete ($total stations processed)"
                )
            } catch (_: CancellationException) {
                persistCacheToDisk()
                publishState(
                    stations = repository.stations.value,
                    isScanning = false,
                    banner = if (!canUseNetworkForLogos()) {
                        "Paused due to Wi-Fi / network constraint"
                    } else {
                        "Logo task stopped (${completed.get()}/$total processed)"
                    }
                )
            } catch (e: Exception) {
                Log.e(TAG, "Logo batch error: ${e.message}")
                persistCacheToDisk()
                publishState(
                    stations = repository.stations.value,
                    isScanning = false,
                    banner = "Logo scan stopped: ${e.localizedMessage ?: "network error"}"
                )
            }
        }
    }

    private suspend fun resolveSingleStation(
        station: Station,
        validateExistingFirst: Boolean
    ) {
        val now = System.currentTimeMillis()
        val audit = LogoAuditor.auditSingleStation(station)

        // 1. If existing logo passed static audit and we're validating it, verify HTTP + decode + resolution
        if (validateExistingFirst && audit.status == LogoStatus.VERIFIED_OFFICIAL && station.logo.isNotBlank()) {
            val check = validator.validateUrl(station.logo)
            if (check.isValid) {
                val upgradedHttps = !check.finalUrl.equals(station.logo, ignoreCase = true)
                records[station.id] = StationLogoRecord(
                    stationId = station.id,
                    resolvedLogoUrl = check.finalUrl,
                    status = LogoStatus.VERIFIED_OFFICIAL,
                    source = if (AkashvaniLogoCatalog.isAirStation(station)) {
                        LogoSource.AKASHVANI_OFFICIAL
                    } else {
                        LogoSource.EXISTING_VERIFIED
                    },
                    attribution = "Verified authentic station logo (${check.widthPx}x${check.heightPx})",
                    widthPx = check.widthPx,
                    heightPx = check.heightPx,
                    mimeType = check.mimeType,
                    lastCheckedAt = now
                )
                if (upgradedHttps) {
                    applyOverridesSafely(mapOf(station.id to check.finalUrl))
                }
                return
            }
        }

        // 2. Discover authentic logo via priority pipeline (Official site -> Radio Browser -> Wikimedia -> Akashvani Official)
        val discovered = discoveryService.discoverLogoForStation(station)
        if (discovered.found && discovered.url.isNotBlank()) {
            records[station.id] = StationLogoRecord(
                stationId = station.id,
                resolvedLogoUrl = discovered.url,
                status = LogoStatus.REPAIRED,
                source = discovered.source,
                attribution = discovered.attribution,
                widthPx = discovered.widthPx,
                heightPx = discovered.heightPx,
                mimeType = discovered.mimeType,
                lastCheckedAt = now
            )
            applyOverridesSafely(mapOf(station.id to discovered.url))
            persistCacheToDisk()
        } else {
            // 3. No verified authentic logo found -> clean fallback artwork (never misrepresented as official logo!)
            records[station.id] = StationLogoRecord(
                stationId = station.id,
                resolvedLogoUrl = "",
                status = LogoStatus.FALLBACK_ARTWORK,
                source = LogoSource.GENERATED_FALLBACK,
                attribution = "Generated initials fallback (not an official logo)",
                failureReason = discovered.failureReason,
                lastCheckedAt = now
            )
            if (station.logo.isNotBlank() && audit.status != LogoStatus.VERIFIED_OFFICIAL) {
                applyOverridesSafely(mapOf(station.id to ""))
            }
        }
    }

    private fun canUseNetworkForLogos(): Boolean {
        if (!isNetworkConnected()) return false
        if (settings.wifiOnlyDownloads && !isOnWifi()) return false
        return true
    }

    private fun isNetworkConnected(): Boolean {
        return try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    private fun isOnWifi(): Boolean {
        return try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } catch (_: Exception) {
            true
        }
    }

    private fun computeDiskCacheBytes(): Long {
        val dir = File(appContext.cacheDir, "station_logos_cache")
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun publishState(
        stations: List<Station>,
        isScanning: Boolean = _state.value.isScanning,
        modeLabel: String = _state.value.scanModeLabel,
        progressDone: Int = _state.value.progressDone,
        progressTotal: Int = _state.value.progressTotal,
        currentName: String = _state.value.currentStationName,
        banner: String = _state.value.statusBanner
    ) {
        var correct = 0
        var missing = 0
        var brokenOrMismatched = 0
        var repaired = 0
        var fallback = 0

        for (st in stations) {
            val status = records[st.id]?.status ?: if (st.logo.isBlank()) LogoStatus.MISSING else LogoStatus.VERIFIED_OFFICIAL
            when (status) {
                LogoStatus.VERIFIED_OFFICIAL -> correct++
                LogoStatus.REPAIRED -> {
                    correct++
                    repaired++
                }
                LogoStatus.MISSING -> missing++
                LogoStatus.BROKEN, LogoStatus.MISMATCHED_PLACEHOLDER -> brokenOrMismatched++
                LogoStatus.FALLBACK_ARTWORK -> fallback++
            }
        }

        _state.value = LogoManagerDashboardState(
            isScanning = isScanning,
            scanModeLabel = modeLabel,
            progressDone = progressDone,
            progressTotal = progressTotal,
            currentStationName = currentName,
            statusBanner = banner,
            totalStations = stations.size,
            correctCount = correct,
            missingCount = missing,
            brokenOrMismatchedCount = brokenOrMismatched,
            repairedCount = repaired,
            fallbackCount = fallback,
            cachedDiskBytes = computeDiskCacheBytes(),
            settings = settings,
            lastRunAt = lastRunAt
        )
    }

    private fun loadCacheFromDisk() {
        try {
            if (!cacheFile.exists()) return
            val root = JSONObject(cacheFile.readText(Charsets.UTF_8))
            val entriesObj = root.optJSONObject("records") ?: return
            val keys = entriesObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val sid = key.toIntOrNull() ?: continue
                val obj = entriesObj.optJSONObject(key) ?: continue
                records[sid] = StationLogoRecord(
                    stationId = sid,
                    resolvedLogoUrl = obj.optString("resolvedLogoUrl", ""),
                    status = LogoStatus.fromWire(obj.optString("status", "MISSING")),
                    source = LogoSource.fromWire(obj.optString("source", "EXISTING_VERIFIED")),
                    attribution = obj.optString("attribution", ""),
                    widthPx = obj.optInt("widthPx", 0),
                    heightPx = obj.optInt("heightPx", 0),
                    mimeType = obj.optString("mimeType", ""),
                    lastCheckedAt = obj.optLong("lastCheckedAt", 0L),
                    failureReason = obj.optString("failureReason", "")
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Ignoring unreadable logo cache: ${e.message}")
        }
    }

    private fun persistCacheToDisk() {
        try {
            val root = JSONObject()
            val entriesObj = JSONObject()
            for ((sid, rec) in records) {
                // Only persist decided records to keep cache compact and fast
                if (rec.status == LogoStatus.REPAIRED ||
                    rec.status == LogoStatus.FALLBACK_ARTWORK ||
                    rec.status == LogoStatus.BROKEN ||
                    (rec.status == LogoStatus.VERIFIED_OFFICIAL && rec.widthPx > 0)
                ) {
                    entriesObj.put(
                        sid.toString(),
                        JSONObject().apply {
                            put("resolvedLogoUrl", rec.resolvedLogoUrl)
                            put("status", rec.status.name)
                            put("source", rec.source.name)
                            put("attribution", rec.attribution)
                            put("widthPx", rec.widthPx)
                            put("heightPx", rec.heightPx)
                            put("mimeType", rec.mimeType)
                            put("lastCheckedAt", rec.lastCheckedAt)
                            put("failureReason", rec.failureReason)
                        }
                    )
                }
            }
            root.put("records", entriesObj)
            val tmp = File(appContext.filesDir, "$CACHE_FILE_NAME.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(cacheFile)) {
                cacheFile.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to persist logo cache: ${e.message}")
        }
    }

    fun cleanup() {
        batchJob?.cancel()
    }

    companion object {
        private const val TAG = "StationLogoManager"
        private const val PREFS_NAME = "wave_radio_logo_manager"
        private const val CACHE_FILE_NAME = "station_logo_cache.json"
        private const val KEY_AUTO_UPDATES = "auto_logo_updates"
        private const val KEY_WIFI_ONLY = "wifi_only_downloads"
        private const val KEY_LAST_RUN_AT = "last_logo_run_at"
        private const val MAX_CONCURRENT_LOGO_FETCHES = 3
    }
}
