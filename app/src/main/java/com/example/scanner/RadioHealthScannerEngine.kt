package com.example.scanner

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import com.example.data.Station
import com.example.data.StationMerger
import com.example.data.StationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.URI
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Intelligent, silent, resumable, adaptive-concurrency Radio Station Health Scanner.
 *
 * Features:
 * - Parallel worker queue with configurable concurrency (1 / 3 / 5 / up to 10) and automatic
 *   throttling on low battery, power-save mode, or memory pressure.
 * - Per-host politeness to respect broadcaster rate limits.
 * - Shared, deduplicated Akashvani GitHub sync on AIR failures (never spams GitHub per station).
 * - Automatic FM & Music repair using genuine alternate URLs from the station and merged master DB.
 * - Persistent resumable queue, detailed 10-field station health records, and scan history.
 */
class RadioHealthScannerEngine(
    context: Context,
    private val repository: StationRepository,
    private val persistence: ScannerPersistence = ScannerPersistence(context),
    private val silentVerifier: SilentAudioVerifier = SilentAudioVerifier(context, repository.streamVerifier)
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val queueLock = Any()
    private val airRefreshMutex = Mutex()
    private var lastForcedAirRefreshMs: Long = 0L

    private var scannerMasterJob: Job? = null
    private var activeQueue: PersistedScanQueue? = null
    private val remainingIds = ArrayDeque<Int>()
    private val completedIds = LinkedHashSet<Int>()
    private val inFlightHosts = ConcurrentHashMap<String, AtomicInteger>()
    private val activeProbes = ConcurrentHashMap<Int, ActiveStationProbe>()
    private val records = ConcurrentHashMap<Int, StationHealthRecord>()
    private var historyList: MutableList<ScanSessionSummary> = mutableListOf()
    private var settings: ScannerSettings = persistence.loadSettings()

    // Session metrics for accurate real-time speed & ETA
    private var sessionStartElapsedMs: Long = 0L
    private var sessionCompletedInRun: Int = 0
    private var sessionWorkingCount: Int = 0
    private var sessionUnstableCount: Int = 0
    private var sessionFailedCount: Int = 0
    private var sessionRepairedCount: Int = 0

    private val _state = MutableStateFlow(ScannerDashboardState())
    val state: StateFlow<ScannerDashboardState> = _state.asStateFlow()

    init {
        loadInitialState()
        // Keep total station counts in sync when Akashvani finishes syncing
        scope.launch {
            repository.stations.collect {
                publishState()
            }
        }
    }

    private fun loadInitialState() {
        records.clear()
        records.putAll(persistence.loadRecords())
        historyList = persistence.loadHistory().toMutableList()
        activeQueue = persistence.loadQueue()
        activeQueue?.let { q ->
            synchronized(queueLock) {
                remainingIds.clear()
                remainingIds.addAll(q.remainingStationIds)
                completedIds.clear()
                completedIds.addAll(q.completedStationIds)
            }
        }
        publishState(
            banner = if (activeQueue != null) {
                "Resumable scan ready (${activeQueue!!.remainingStationIds.size} remaining)"
            } else {
                "Ready to scan"
            }
        )
    }

    fun updateSettings(transform: (ScannerSettings) -> ScannerSettings) {
        settings = transform(settings)
        persistence.saveSettings(settings)
        publishState()
    }

    /**
     * Checks if an automatic scheduled incremental scan is due (and allowed by Wi-Fi setting).
     * Never unnecessarily rescans already-healthy stations on launch.
     */
    fun checkScheduledScanOnForeground() {
        if (_state.value.isRunning) return
        val interval = settings.scheduleInterval
        if (interval == ScheduleInterval.MANUAL_ONLY || interval.intervalMs <= 0L) return

        val now = System.currentTimeMillis()
        val elapsed = now - settings.lastScheduledScanAt
        if (settings.lastScheduledScanAt > 0L && elapsed < interval.intervalMs) return

        if (settings.wifiOnly && !isOnWifi()) {
            publishState(banner = "Scheduled scan waiting for Wi-Fi")
            return
        }
        if (!isNetworkConnected()) return

        // Resume persisted queue first if one exists, otherwise launch incremental priority scan
        if (activeQueue != null && remainingIds.isNotEmpty()) {
            resumeScan()
            return
        }

        val allStations = repository.stations.value
        if (allStations.isEmpty()) return

        val incrementalQueue = buildPrioritizedQueue(
            stations = allStations,
            records = records,
            target = ScanTarget.ALL_STATIONS,
            selectedCategory = settings.selectedCategory,
            selectedIds = emptySet(),
            incrementalSkipHealthy = true,
            staleThresholdMs = interval.intervalMs
        )
        if (incrementalQueue.isEmpty()) {
            updateSettings { it.copy(lastScheduledScanAt = now) }
            return
        }

        updateSettings { it.copy(lastScheduledScanAt = now) }
        launchQueue(
            stationIds = incrementalQueue.map { it.id },
            mode = settings.mode,
            durationSec = settings.effectiveDurationSeconds(),
            targetLabel = "Scheduled (${interval.label})",
            target = ScanTarget.ALL_STATIONS,
            categoryFilter = ""
        )
    }

    fun startScan(
        overrideMode: ScanMode? = null,
        overrideTarget: ScanTarget? = null,
        overrideCategory: String? = null,
        selectedStationIds: Set<Int> = emptySet()
    ) {
        val chosenMode = overrideMode ?: settings.mode
        val chosenTarget = overrideTarget ?: settings.target
        val chosenCategory = overrideCategory ?: settings.selectedCategory
        updateSettings {
            it.copy(
                mode = chosenMode,
                target = chosenTarget,
                selectedCategory = chosenCategory
            )
        }

        if (!isNetworkConnected()) {
            publishState(banner = "No internet connection — scan paused until online")
            return
        }
        if (settings.wifiOnly && !isOnWifi()) {
            publishState(banner = "Wi-Fi Only enabled — connect to Wi-Fi or disable the toggle")
            return
        }

        val allStations = repository.stations.value
        val planned = buildPrioritizedQueue(
            stations = allStations,
            records = records,
            target = chosenTarget,
            selectedCategory = chosenCategory,
            selectedIds = selectedStationIds,
            incrementalSkipHealthy = false,
            staleThresholdMs = 7L * 24L * 3600_000L
        )

        if (planned.isEmpty()) {
            publishState(banner = "No stations match '${chosenTarget.label}'")
            return
        }

        val targetLabel = if (chosenTarget == ScanTarget.BY_CATEGORY) {
            "Category: $chosenCategory"
        } else {
            chosenTarget.label
        }

        launchQueue(
            stationIds = planned.map { it.id },
            mode = chosenMode,
            durationSec = settings.effectiveDurationSeconds(),
            targetLabel = targetLabel,
            target = chosenTarget,
            categoryFilter = chosenCategory
        )
    }

    fun retryFailedStations() {
        startScan(overrideTarget = ScanTarget.FAILED)
    }

    fun pauseScan() {
        if (!_state.value.isRunning) return
        scannerMasterJob?.cancel()
        scannerMasterJob = null
        synchronized(queueLock) {
            // Put any currently in-flight stations back at the front of the queue so they aren't skipped
            val inFlightIds = activeProbes.keys.toList()
            inFlightIds.reversed().forEach { sid ->
                if (!completedIds.contains(sid) && !remainingIds.contains(sid)) {
                    remainingIds.addFirst(sid)
                }
            }
            activeProbes.clear()
            inFlightHosts.clear()
            activeQueue = activeQueue?.copy(
                remainingStationIds = remainingIds.toList(),
                completedStationIds = completedIds.toList(),
                isPaused = true
            )
            persistence.saveQueue(activeQueue)
        }
        persistence.saveRecords(records)
        publishState(
            isRunning = false,
            isPaused = true,
            banner = "Scan paused — progress saved (${remainingIds.size} remaining)"
        )
    }

    fun resumeScan() {
        if (_state.value.isRunning) return
        val saved = activeQueue ?: persistence.loadQueue() ?: run {
            startScan()
            return
        }
        if (saved.remainingStationIds.isEmpty()) {
            activeQueue = null
            persistence.saveQueue(null)
            publishState(isRunning = false, isPaused = false, banner = "No remaining stations to resume")
            return
        }
        if (!isNetworkConnected()) {
            publishState(isRunning = false, isPaused = true, banner = "Offline — waiting for network to resume")
            return
        }
        if (settings.wifiOnly && !isOnWifi()) {
            publishState(isRunning = false, isPaused = true, banner = "Wi-Fi Only enabled — waiting for Wi-Fi")
            return
        }

        synchronized(queueLock) {
            remainingIds.clear()
            remainingIds.addAll(saved.remainingStationIds)
            completedIds.clear()
            completedIds.addAll(saved.completedStationIds)
            activeQueue = saved.copy(isPaused = false)
            persistence.saveQueue(activeQueue)
        }

        val mode = ScanMode.fromName(saved.modeName)
        val target = ScanTarget.fromName(saved.targetName)
        val targetLabel = if (target == ScanTarget.BY_CATEGORY && saved.categoryFilter.isNotBlank()) {
            "Category: ${saved.categoryFilter}"
        } else {
            target.label
        }
        runWorkerLoop(
            mode = mode,
            durationSec = saved.durationPerStationSec,
            targetLabel = targetLabel
        )
    }

    fun stopScan() {
        scannerMasterJob?.cancel()
        scannerMasterJob = null
        val queueSnapshot = activeQueue
        val scannedInSession = completedIds.size
        synchronized(queueLock) {
            activeProbes.clear()
            inFlightHosts.clear()
            remainingIds.clear()
            completedIds.clear()
            activeQueue = null
        }
        persistence.saveQueue(null)
        persistence.saveRecords(records)

        if (queueSnapshot != null && scannedInSession > 0) {
            recordSessionSummary(queueSnapshot, scannedInSession, "Stopped by user")
        }

        publishState(
            isRunning = false,
            isPaused = false,
            banner = "Scan stopped"
        )
    }

    fun clearScanHistory() {
        historyList.clear()
        persistence.saveHistory(emptyList())
        publishState(banner = "Scan history cleared")
    }

    fun buildExportContent(format: ExportFormat, filter: ExportFilter): String {
        val stations = repository.stations.value
        val snapshot = records.toMap()
        return when (format) {
            ExportFormat.JSON -> ScannerPersistence.buildExportJson(stations, snapshot, filter)
            ExportFormat.CSV -> ScannerPersistence.buildExportCsv(stations, snapshot, filter)
        }
    }

    private fun launchQueue(
        stationIds: List<Int>,
        mode: ScanMode,
        durationSec: Int,
        targetLabel: String,
        target: ScanTarget,
        categoryFilter: String
    ) {
        scannerMasterJob?.cancel()
        scannerMasterJob = null

        val now = System.currentTimeMillis()
        synchronized(queueLock) {
            activeProbes.clear()
            inFlightHosts.clear()
            remainingIds.clear()
            remainingIds.addAll(stationIds)
            completedIds.clear()
            activeQueue = PersistedScanQueue(
                remainingStationIds = stationIds,
                completedStationIds = emptyList(),
                totalQueued = stationIds.size,
                modeName = mode.name,
                targetName = target.name,
                durationPerStationSec = durationSec,
                categoryFilter = categoryFilter,
                sessionStartedAt = now,
                isPaused = false
            )
            persistence.saveQueue(activeQueue)
        }

        sessionWorkingCount = 0
        sessionUnstableCount = 0
        sessionFailedCount = 0
        sessionRepairedCount = 0

        runWorkerLoop(mode, durationSec, targetLabel)
    }

    private fun runWorkerLoop(
        mode: ScanMode,
        durationSec: Int,
        targetLabel: String
    ) {
        sessionStartElapsedMs = SystemClock.elapsedRealtime()
        sessionCompletedInRun = 0
        publishState(
            isRunning = true,
            isPaused = false,
            banner = "Scanning $targetLabel (${mode.label}, ${durationSec}s/station)"
        )

        scannerMasterJob = scope.launch {
            val workerJobs = mutableListOf<Job>()
            try {
                while (isActive) {
                    // Check network & Wi-Fi constraints continuously
                    if (!isNetworkConnected()) {
                        pauseDueToConstraint("Paused: Internet connection lost — progress saved")
                        return@launch
                    }
                    if (settings.wifiOnly && !isOnWifi()) {
                        pauseDueToConstraint("Paused: Waiting for Wi-Fi connection — progress saved")
                        return@launch
                    }

                    // Clean up completed worker handles
                    workerJobs.removeAll { !it.isActive }

                    val (effectiveLimit, throttleNote) = computeAdaptiveConcurrency(settings.concurrencyProfile)
                    val nextStationId = synchronized(queueLock) {
                        if (workerJobs.size >= effectiveLimit) {
                            null
                        } else {
                            dequeueNextPoliteStationId()
                        }
                    }

                    if (nextStationId != null) {
                        val station = repository.getStationById(nextStationId)
                        if (station == null) {
                            markCompleted(nextStationId)
                            continue
                        }
                        val hostKey = extractHost(station.url)
                        inFlightHosts.computeIfAbsent(hostKey) { AtomicInteger(0) }.incrementAndGet()

                        val job = launch {
                            try {
                                scanSingleStation(station, mode, durationSec)
                            } finally {
                                inFlightHosts[hostKey]?.decrementAndGet()
                                activeProbes.remove(station.id)
                            }
                        }
                        workerJobs.add(job)
                        publishState(
                            isRunning = true,
                            isPaused = false,
                            effectiveConcurrency = effectiveLimit,
                            throttleNote = throttleNote
                        )
                    } else {
                        val allEmpty = synchronized(queueLock) { remainingIds.isEmpty() } && workerJobs.isEmpty()
                        if (allEmpty) {
                            break
                        }
                        publishState(
                            isRunning = true,
                            isPaused = false,
                            effectiveConcurrency = effectiveLimit,
                            throttleNote = throttleNote
                        )
                        delay(350L)
                    }
                }

                // Completed all queued stations!
                val finishedQueue = activeQueue
                val totalDone = completedIds.size
                synchronized(queueLock) {
                    activeQueue = null
                    activeProbes.clear()
                    inFlightHosts.clear()
                }
                persistence.saveQueue(null)
                persistence.saveRecords(records)

                if (finishedQueue != null) {
                    recordSessionSummary(finishedQueue, totalDone, "Completed")
                }

                publishState(
                    isRunning = false,
                    isPaused = false,
                    banner = "Scan completed ($totalDone checked • $sessionWorkingCount working • $sessionRepairedCount repaired)"
                )
            } catch (e: CancellationException) {
                workerJobs.forEach { it.cancel() }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scanner loop error: ${e.message}")
                pauseDueToConstraint("Scanner paused: ${e.localizedMessage ?: "unexpected error"}")
            }
        }
    }

    private fun pauseDueToConstraint(message: String) {
        synchronized(queueLock) {
            val inFlightIds = activeProbes.keys.toList()
            inFlightIds.reversed().forEach { sid ->
                if (!completedIds.contains(sid) && !remainingIds.contains(sid)) {
                    remainingIds.addFirst(sid)
                }
            }
            activeProbes.clear()
            inFlightHosts.clear()
            activeQueue = activeQueue?.copy(
                remainingStationIds = remainingIds.toList(),
                completedStationIds = completedIds.toList(),
                isPaused = true
            )
            persistence.saveQueue(activeQueue)
        }
        persistence.saveRecords(records)
        publishState(isRunning = false, isPaused = true, banner = message)
    }

    /**
     * Dequeues the next station while trying to avoid hammering the exact same broadcaster host
     * concurrently across parallel workers.
     */
    private fun dequeueNextPoliteStationId(): Int? {
        if (remainingIds.isEmpty()) return null
        val maxLookahead = minOf(remainingIds.size, 15)
        for (idx in 0 until maxLookahead) {
            val candidateId = remainingIds.elementAt(idx)
            val st = repository.getStationById(candidateId) ?: return remainingIds.removeAt(idx)
            val host = extractHost(st.url)
            val activeOnHost = inFlightHosts[host]?.get() ?: 0
            if (activeOnHost == 0) {
                return remainingIds.removeAt(idx)
            }
        }
        return remainingIds.removeFirst()
    }

    private suspend fun scanSingleStation(
        initialStation: Station,
        mode: ScanMode,
        durationSec: Int
    ) {
        var station = initialStation
        val isAirStation = isAkashvaniStation(station)
        if (isAirStation) {
            activeProbes[station.id] = ActiveStationProbe(
                stationId = station.id,
                stationName = station.name,
                phase = "Fetching live Akashvani URL...",
                elapsedPlaybackSeconds = 0,
                targetPlaybackSeconds = durationSec,
                bufferingEvents = 0
            )
            publishState(isRunning = true, isPaused = false)
            station = repository.ensureFreshAkashvaniForPlayback(station, forceRefresh = false)
        }

        activeProbes[station.id] = ActiveStationProbe(
            stationId = station.id,
            stationName = station.name,
            phase = "Connecting...",
            elapsedPlaybackSeconds = 0,
            targetPlaybackSeconds = durationSec,
            bufferingEvents = 0
        )
        publishState(isRunning = true, isPaused = false)

        val primaryResult = silentVerifier.verifyUrlSilently(
            url = station.url,
            targetPlaybackSeconds = durationSec
        ) { phase, elapsed, buffers ->
            activeProbes[station.id] = ActiveStationProbe(
                stationId = station.id,
                stationName = station.name,
                phase = phase,
                elapsedPlaybackSeconds = elapsed,
                targetPlaybackSeconds = durationSec,
                bufferingEvents = buffers
            )
            publishState(isRunning = true, isPaused = false)
        }

        var finalStatus = primaryResult.status
        var finalUrl = station.url
        var finalConnectionMs = primaryResult.connectionTimeMs
        var finalPlaybackSec = primaryResult.verifiedPlaybackSeconds
        var finalBuffering = primaryResult.bufferingEvents
        var finalFailureReason = primaryResult.failureReason
        var repairStatus = "None"
        var finalAlternates = station.alternateUrls

        val shouldAttemptRepair = finalStatus.isFailure() ||
            (mode == ScanMode.DEEP && finalStatus == HealthScanStatus.UNSTABLE)

        if (shouldAttemptRepair) {
            if (isAirStation) {
                // Step 6: Dynamic AIR verification with shared deduplicated GitHub force-refresh
                activeProbes[station.id] = ActiveStationProbe(
                    stationId = station.id,
                    stationName = station.name,
                    phase = "Force-refreshing live Akashvani...",
                    elapsedPlaybackSeconds = 0,
                    targetPlaybackSeconds = durationSec,
                    bufferingEvents = 0
                )
                publishState(isRunning = true, isPaused = false)

                val refreshed = refreshAkashvaniStationWithCooldown(station)
                if (!refreshed.url.equals(station.url, ignoreCase = true) || finalStatus.isFailure()) {
                    station = refreshed
                    val retryAir = silentVerifier.verifyUrlSilently(
                        url = refreshed.url,
                        targetPlaybackSeconds = durationSec
                    ) { phase, elapsed, buffers ->
                        activeProbes[station.id] = ActiveStationProbe(
                            stationId = station.id,
                            stationName = station.name,
                            phase = "AIR Retry: $phase",
                            elapsedPlaybackSeconds = elapsed,
                            targetPlaybackSeconds = durationSec,
                            bufferingEvents = buffers
                        )
                        publishState(isRunning = true, isPaused = false)
                    }
                    if (retryAir.status == HealthScanStatus.VERIFIED_WORKING || retryAir.status == HealthScanStatus.UNSTABLE) {
                        finalStatus = HealthScanStatus.AUTOMATICALLY_REPAIRED
                        finalUrl = refreshed.url
                        finalConnectionMs = retryAir.connectionTimeMs
                        finalPlaybackSec = retryAir.verifiedPlaybackSeconds
                        finalBuffering = retryAir.bufferingEvents
                        finalFailureReason = ""
                        repairStatus = "Repaired via live Akashvani GitHub sync"
                        finalAlternates = refreshed.alternateUrls
                    } else {
                        repairStatus = "Akashvani force-refreshed — stream still unavailable"
                        finalFailureReason = retryAir.failureReason.ifBlank { finalFailureReason }
                        repository.recordPlaybackFailureDiagnostic(station.name, refreshed.url, finalFailureReason)
                    }
                }
            }

            // Step 7: Automatic FM & Music station repair using genuine alternatives (also fallback for AIR)
            if (finalStatus != HealthScanStatus.AUTOMATICALLY_REPAIRED) {
                val candidateAlts = findMatchingAlternativeUrls(station, repository.stations.value)
                    .take(MAX_ALTERNATE_REPAIR_ATTEMPTS)

                if (candidateAlts.isNotEmpty()) {
                    var repairedWithAlt = false
                    for ((altIdx, altUrl) in candidateAlts.withIndex()) {
                        activeProbes[station.id] = ActiveStationProbe(
                            stationId = station.id,
                            stationName = station.name,
                            phase = "Testing alternate ${altIdx + 1}/${candidateAlts.size}...",
                            elapsedPlaybackSeconds = 0,
                            targetPlaybackSeconds = durationSec,
                            bufferingEvents = 0
                        )
                        publishState(isRunning = true, isPaused = false)

                        val altOutcome = silentVerifier.verifyUrlSilently(
                            url = altUrl,
                            targetPlaybackSeconds = durationSec
                        ) { phase, elapsed, buffers ->
                            activeProbes[station.id] = ActiveStationProbe(
                                stationId = station.id,
                                stationName = station.name,
                                phase = "Alt ${altIdx + 1}: $phase",
                                elapsedPlaybackSeconds = elapsed,
                                targetPlaybackSeconds = durationSec,
                                bufferingEvents = buffers
                            )
                            publishState(isRunning = true, isPaused = false)
                        }

                        if (altOutcome.status == HealthScanStatus.VERIFIED_WORKING || altOutcome.status == HealthScanStatus.UNSTABLE) {
                            val updatedAlts = LinkedHashSet<String>()
                            if (station.url.isNotBlank() && !station.url.equals(altUrl, ignoreCase = true)) {
                                updatedAlts.add(station.url)
                            }
                            candidateAlts.filterNot { it.equals(altUrl, ignoreCase = true) }.forEach { updatedAlts.add(it) }
                            station.alternateUrls.filterNot { it.equals(altUrl, ignoreCase = true) }.forEach { updatedAlts.add(it) }

                            finalStatus = HealthScanStatus.AUTOMATICALLY_REPAIRED
                            finalUrl = altUrl
                            finalConnectionMs = altOutcome.connectionTimeMs
                            finalPlaybackSec = altOutcome.verifiedPlaybackSeconds
                            finalBuffering = altOutcome.bufferingEvents
                            finalFailureReason = ""
                            repairStatus = "Repaired via verified alternate URL"
                            finalAlternates = updatedAlts.toList()
                            repairedWithAlt = true
                            break
                        }
                    }
                    if (!repairedWithAlt && repairStatus == "None") {
                        repairStatus = "Tested ${candidateAlts.size} alternate(s) — none working"
                    }
                }
            }
        }

        val now = System.currentTimeMillis()
        val prevRecord = records[station.id]
        val isSuccess = finalStatus == HealthScanStatus.VERIFIED_WORKING ||
            finalStatus == HealthScanStatus.AUTOMATICALLY_REPAIRED ||
            finalStatus == HealthScanStatus.UNSTABLE

        val record = StationHealthRecord(
            stationId = station.id,
            stationName = station.name,
            category = station.category,
            currentUrl = finalUrl,
            status = finalStatus,
            connectionTimeMs = finalConnectionMs,
            verifiedPlaybackSeconds = finalPlaybackSec,
            bufferingEvents = finalBuffering,
            lastSuccessfulScanAt = if (isSuccess) now else (prevRecord?.lastSuccessfulScanAt ?: 0L),
            lastFailedScanAt = if (!isSuccess) now else (prevRecord?.lastFailedScanAt ?: 0L),
            alternativeUrlsCount = finalAlternates.size,
            failureReason = finalFailureReason,
            repairStatus = repairStatus,
            scannedAt = now
        )
        records[station.id] = record

        // Push verified / repaired status back into StationRepository (preserving station ID & favorites).
        // For AIR stations, never let outdated bundled alternates override the live GitHub stream_url.
        val promoted = if (finalStatus == HealthScanStatus.AUTOMATICALLY_REPAIRED && !isAirStation) finalUrl else null
        repository.updateStationStatus(
            stationId = station.id,
            status = finalStatus.toStreamStatus(),
            note = when (finalStatus) {
                HealthScanStatus.AUTOMATICALLY_REPAIRED -> repairStatus
                HealthScanStatus.VERIFIED_WORKING -> "Verified ${finalPlaybackSec}s silent playback (${finalConnectionMs}ms)"
                HealthScanStatus.UNSTABLE -> finalFailureReason.ifBlank { "Unstable (${finalBuffering} buffers)" }
                else -> finalFailureReason.ifBlank { finalStatus.label }
            },
            verifiedAt = if (isSuccess) now else null,
            promotedUrl = promoted,
            updatedAlternates = if (promoted != null) finalAlternates else null,
            repaired = finalStatus == HealthScanStatus.AUTOMATICALLY_REPAIRED
        )

        synchronized(queueLock) {
            completedIds.add(station.id)
            sessionCompletedInRun++
            when (finalStatus) {
                HealthScanStatus.VERIFIED_WORKING -> sessionWorkingCount++
                HealthScanStatus.AUTOMATICALLY_REPAIRED -> {
                    sessionWorkingCount++
                    sessionRepairedCount++
                }
                HealthScanStatus.UNSTABLE -> sessionUnstableCount++
                else -> if (finalStatus.isFailure()) sessionFailedCount++
            }
            activeQueue = activeQueue?.copy(
                remainingStationIds = remainingIds.toList(),
                completedStationIds = completedIds.toList()
            )
            persistence.saveQueue(activeQueue)
        }
        persistence.saveRecords(records)
        publishState(isRunning = true, isPaused = false)
    }

    private fun markCompleted(stationId: Int) {
        synchronized(queueLock) {
            completedIds.add(stationId)
            activeQueue = activeQueue?.copy(
                remainingStationIds = remainingIds.toList(),
                completedStationIds = completedIds.toList()
            )
            persistence.saveQueue(activeQueue)
        }
    }

    private suspend fun refreshAkashvaniStationWithCooldown(station: Station): Station {
        return airRefreshMutex.withLock {
            val now = SystemClock.elapsedRealtime()
            val force = lastForcedAirRefreshMs <= 0L || (now - lastForcedAirRefreshMs) >= AIR_REFRESH_COOLDOWN_MS
            if (force) {
                lastForcedAirRefreshMs = now
            }
            repository.ensureFreshAkashvaniForPlayback(station, forceRefresh = force)
        }
    }

    private fun recordSessionSummary(
        queue: PersistedScanQueue,
        scannedCount: Int,
        outcome: String
    ) {
        val mode = ScanMode.fromName(queue.modeName)
        val target = ScanTarget.fromName(queue.targetName)
        val targetLabel = if (target == ScanTarget.BY_CATEGORY && queue.categoryFilter.isNotBlank()) {
            "Category: ${queue.categoryFilter}"
        } else {
            target.label
        }
        val summary = ScanSessionSummary(
            id = UUID.randomUUID().toString(),
            startedAt = queue.sessionStartedAt,
            endedAt = System.currentTimeMillis(),
            modeLabel = mode.label,
            targetLabel = targetLabel,
            durationPerStationSec = queue.durationPerStationSec,
            totalQueued = queue.totalQueued,
            scannedCount = scannedCount,
            workingCount = sessionWorkingCount,
            unstableCount = sessionUnstableCount,
            failedCount = sessionFailedCount,
            repairedCount = sessionRepairedCount,
            outcome = outcome
        )
        historyList.add(0, summary)
        if (historyList.size > 40) {
            historyList = historyList.take(40).toMutableList()
        }
        persistence.saveHistory(historyList)
    }

    private fun computeAdaptiveConcurrency(profile: ConcurrencyProfile): Pair<Int, String> {
        var limit = profile.maxConcurrent
        val notes = mutableListOf<String>()

        // 1. Power save mode or low battery (< 20% and unplugged)
        try {
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm?.isPowerSaveMode == true) {
                limit = minOf(limit, 1)
                notes.add("Power Saver active")
            }
            val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (batteryIntent != null) {
                val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                val pct = (level * 100) / scale
                if (level >= 0 && pct <= 20 && !isCharging) {
                    limit = minOf(limit, 1)
                    notes.add("Low battery ($pct%)")
                }
            }
        } catch (_: Exception) {
        }

        // 2. Memory pressure check
        try {
            val runtime = Runtime.getRuntime()
            val usedBytes = runtime.totalMemory() - runtime.freeMemory()
            val maxBytes = runtime.maxMemory().coerceAtLeast(1L)
            val heapRatio = usedBytes.toDouble() / maxBytes.toDouble()
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            if (memInfo.lowMemory || heapRatio > 0.78) {
                limit = minOf(limit, 2)
                notes.add("Memory pressure")
            }
        } catch (_: Exception) {
        }

        // 3. Metered cellular network cap
        if (!isOnWifi() && limit > 3) {
            limit = 3
            notes.add("Cellular network cap")
        }

        val noteText = if (notes.isEmpty()) "" else "Throttled to ${limit}x (${notes.joinToString(", ")})"
        return limit.coerceAtLeast(1) to noteText
    }

    private fun isNetworkConnected(): Boolean {
        return try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    private fun isOnWifi(): Boolean {
        return try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } catch (_: Exception) {
            true
        }
    }

    private fun publishState(
        isRunning: Boolean = _state.value.isRunning,
        isPaused: Boolean = _state.value.isPaused,
        effectiveConcurrency: Int = _state.value.effectiveConcurrency,
        throttleNote: String = _state.value.throttleNote,
        banner: String = _state.value.statusBanner
    ) {
        val allStations = repository.stations.value
        val recordSnapshot = records.toMap()

        var working = 0
        var unstable = 0
        var failed = 0
        var unverified = 0
        var repaired = 0

        for (st in allStations) {
            val status = recordSnapshot[st.id]?.status ?: HealthScanStatus.fromStreamStatus(st.status)
            when (status) {
                HealthScanStatus.VERIFIED_WORKING -> working++
                HealthScanStatus.AUTOMATICALLY_REPAIRED -> {
                    working++
                    repaired++
                }
                HealthScanStatus.UNSTABLE -> unstable++
                HealthScanStatus.UNVERIFIED, HealthScanStatus.CURRENTLY_SCANNING -> unverified++
                else -> if (status.isFailure()) failed++
            }
        }

        val (queuedTotal, scannedInQueue, remainingCount) = synchronized(queueLock) {
            val q = activeQueue
            if (q != null) {
                Triple(q.totalQueued, completedIds.size, remainingIds.size + activeProbes.size)
            } else {
                Triple(allStations.size, recordSnapshot.size, (allStations.size - recordSnapshot.size).coerceAtLeast(0))
            }
        }

        val progressPct = if (queuedTotal > 0) {
            ((scannedInQueue * 100) / queuedTotal).coerceIn(0, 100)
        } else {
            0
        }

        var speedPerMin = 0.0
        var etaSeconds = 0L
        if (isRunning && sessionStartElapsedMs > 0L) {
            val elapsedMin = (SystemClock.elapsedRealtime() - sessionStartElapsedMs) / 60_000.0
            if (sessionCompletedInRun > 0 && elapsedMin > 0.02) {
                speedPerMin = sessionCompletedInRun / elapsedMin
                etaSeconds = if (speedPerMin > 0.01) {
                    ((remainingCount / speedPerMin) * 60.0).toLong()
                } else {
                    0L
                }
            } else {
                // Estimate from active duration & concurrency while first station finishes
                val dur = activeQueue?.durationPerStationSec ?: settings.effectiveDurationSeconds()
                val eff = effectiveConcurrency.coerceAtLeast(1)
                speedPerMin = (60.0 / dur.coerceAtLeast(15)) * eff
                etaSeconds = ((remainingCount.toLong() * dur) / eff)
            }
        }

        _state.value = ScannerDashboardState(
            isRunning = isRunning,
            isPaused = isPaused,
            hasResumableQueue = activeQueue != null && remainingCount > 0 && !isRunning,
            settings = settings,
            effectiveConcurrency = effectiveConcurrency,
            throttleNote = throttleNote,
            totalStations = allStations.size,
            totalQueued = queuedTotal,
            stationsScanned = scannedInQueue,
            remainingStations = remainingCount,
            workingStations = working,
            unstableStations = unstable,
            failedStations = failed,
            unverifiedStations = unverified,
            repairedStations = repaired,
            stationsPerMinute = speedPerMin,
            estimatedRemainingSeconds = etaSeconds,
            overallProgressPercent = progressPct,
            activeScans = activeProbes.values.sortedBy { it.stationName },
            statusBanner = banner,
            history = historyList.toList(),
            records = recordSnapshot
        )
    }

    companion object {
        private const val TAG = "RadioHealthScanner"
        private const val AIR_REFRESH_COOLDOWN_MS = 90_000L
        private const val MAX_ALTERNATE_REPAIR_ATTEMPTS = 3

        fun isAkashvaniStation(station: Station): Boolean {
            return StationMerger.isAkashvaniStation(station)
        }

        fun extractHost(url: String): String {
            return try {
                URI(url.trim()).host?.lowercase() ?: "unknown"
            } catch (_: Exception) {
                "unknown"
            }
        }

        /**
         * Finds genuine alternative streaming URLs for a failed station:
         * 1. Stored station.alternateUrls (merged from radio_master_import.json)
         * 2. Normalized name-matched sibling records in the unified station database
         * Never invents URLs; prefers HTTPS alternates first.
         */
        fun findMatchingAlternativeUrls(
            station: Station,
            allStations: List<Station>
        ): List<String> {
            val primaryTrim = station.url.trim()
            val collected = LinkedHashSet<String>()

            station.alternateUrls.forEach { alt ->
                val clean = alt.trim()
                if (clean.isNotBlank() && !clean.equals(primaryTrim, ignoreCase = true)) {
                    collected.add(clean)
                }
            }

            val normTarget = StationMerger.normalizeKey(station.name)
            if (normTarget.length >= 4) {
                for (other in allStations) {
                    if (other.id == station.id) continue
                    val normOther = StationMerger.normalizeKey(other.name)
                    if (normOther == normTarget) {
                        val otherPrimary = other.url.trim()
                        if (otherPrimary.isNotBlank() && !otherPrimary.equals(primaryTrim, ignoreCase = true)) {
                            collected.add(otherPrimary)
                        }
                        other.alternateUrls.forEach { alt ->
                            val clean = alt.trim()
                            if (clean.isNotBlank() && !clean.equals(primaryTrim, ignoreCase = true)) {
                                collected.add(clean)
                            }
                        }
                    }
                }
            }

            // HTTPS first, then HTTP
            val https = collected.filter { it.startsWith("https://", ignoreCase = true) }
            val other = collected.filterNot { it.startsWith("https://", ignoreCase = true) }
            return https + other
        }

        /**
         * Builds the prioritized station scanning queue according to the 6-tier priority policy:
         * 1. Failed stations
         * 2. Expired / outdated AIR URLs
         * 3. Previously unstable stations
         * 4. Newly imported stations (not yet verified)
         * 5. Stations not recently verified
         * 6. Previously verified working stations (skipped in automatic incremental scans)
         */
        fun buildPrioritizedQueue(
            stations: List<Station>,
            records: Map<Int, StationHealthRecord>,
            target: ScanTarget,
            selectedCategory: String,
            selectedIds: Set<Int>,
            incrementalSkipHealthy: Boolean,
            staleThresholdMs: Long,
            nowMs: Long = System.currentTimeMillis()
        ): List<Station> {
            val filtered = stations.filter { st ->
                val status = records[st.id]?.status ?: HealthScanStatus.fromStreamStatus(st.status)
                when (target) {
                    ScanTarget.ALL_STATIONS -> true
                    ScanTarget.SELECTED_STATIONS -> st.id in selectedIds
                    ScanTarget.BY_CATEGORY -> matchesCategoryFilter(st, selectedCategory)
                    ScanTarget.UNVERIFIED -> status == HealthScanStatus.UNVERIFIED
                    ScanTarget.FAILED -> status.isFailure() || status == HealthScanStatus.UNSTABLE
                    ScanTarget.AIR_STATIONS -> isAkashvaniStation(st)
                    ScanTarget.FM_AND_MUSIC -> !isAkashvaniStation(st) &&
                        !st.category.contains("News", ignoreCase = true)
                }
            }

            val candidates = if (incrementalSkipHealthy) {
                filtered.filter { st ->
                    val rec = records[st.id]
                    val status = rec?.status ?: HealthScanStatus.fromStreamStatus(st.status)
                    val lastOk = rec?.lastSuccessfulScanAt ?: st.lastVerifiedAt
                    val recentlyVerified = status.isHealthy() && lastOk > 0L && (nowMs - lastOk) < staleThresholdMs
                    !recentlyVerified
                }
            } else {
                filtered
            }

            return candidates.sortedWith(
                compareBy<Station>(
                    { stationPriorityRank(it, records[it.id], staleThresholdMs, nowMs) },
                    { records[it.id]?.scannedAt ?: it.lastVerifiedAt },
                    { it.id }
                )
            )
        }

        fun stationPriorityRank(
            station: Station,
            record: StationHealthRecord?,
            staleThresholdMs: Long,
            nowMs: Long
        ): Int {
            val status = record?.status ?: HealthScanStatus.fromStreamStatus(station.status)
            // Tier 1: Failed stations
            if (status.isFailure()) return 1
            // Tier 2: Expired or outdated AIR URLs
            if (isAkashvaniStation(station) && (
                    station.url.contains("bitgravity.com", ignoreCase = true) ||
                        status == HealthScanStatus.UNVERIFIED
                    )
            ) {
                return 2
            }
            // Tier 3: Previously unstable stations
            if (status == HealthScanStatus.UNSTABLE) return 3
            // Tier 4: Newly imported stations (not yet verified)
            if ((station.source == "master_import" || station.source == "akashvani") && !status.isHealthy()) {
                return 4
            }
            // Tier 5: Stations not recently verified
            val lastOk = record?.lastSuccessfulScanAt ?: station.lastVerifiedAt
            if (!status.isHealthy() || lastOk <= 0L || (nowMs - lastOk) >= staleThresholdMs) {
                return 5
            }
            // Tier 6: Previously verified working stations
            return 6
        }

        private fun matchesCategoryFilter(station: Station, category: String): Boolean {
            if (category.isBlank() || category.equals("All Stations", ignoreCase = true)) return true
            val cat = station.category
            val lang = station.language
            val name = station.name
            return when (category) {
                "All India Radio", "AIR" -> isAkashvaniStation(station)
                "FM Radio" -> name.contains("FM", ignoreCase = true) || cat.contains("FM", ignoreCase = true)
                "Music" -> !cat.contains("News", ignoreCase = true) && !cat.contains("Talk", ignoreCase = true)
                "Bollywood" -> cat.contains("Bollywood", ignoreCase = true) || name.contains("Bollywood", ignoreCase = true)
                "Hindi" -> cat.contains("Hindi", ignoreCase = true) || lang.contains("Hindi", ignoreCase = true) || cat.contains("Bollywood", ignoreCase = true)
                "Regional Radio" -> listOf("Tamil", "Telugu", "Malayalam", "Marathi", "Bengali", "Bangla", "Gujarati", "Kannada", "Bhojpuri", "North East")
                    .any { r -> cat.contains(r, ignoreCase = true) || lang.contains(r, ignoreCase = true) }
                "Retro Music" -> cat.contains("Retro", ignoreCase = true) || cat.contains("Classic", ignoreCase = true) || cat.contains("Evergreen", ignoreCase = true)
                "Devotional" -> cat.contains("Devotional", ignoreCase = true) || cat.contains("Bhakt", ignoreCase = true)
                "Classical" -> cat.contains("Classical", ignoreCase = true) || name.contains("Raagam", ignoreCase = true)
                "Artist Radio" -> cat.contains("Artist", ignoreCase = true)
                "International" -> cat.contains("International", ignoreCase = true) || cat.contains("English", ignoreCase = true)
                "News" -> cat.contains("News", ignoreCase = true) || name.contains("News", ignoreCase = true)
                "Community Radio" -> cat.contains("Community", ignoreCase = true)
                else -> cat.contains(category, ignoreCase = true) || lang.contains(category, ignoreCase = true)
            }
        }
    }
}
