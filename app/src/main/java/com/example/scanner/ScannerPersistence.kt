package com.example.scanner

import android.content.Context
import android.util.Log
import com.example.data.Station
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Atomic local disk persistence for scanner settings, per-station health records,
 * resumable scan queue progress, and scan history.
 * Also provides pure JSON and CSV health report builders.
 */
class ScannerPersistence(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val recordsFile = File(appContext.filesDir, "radio_health_scanner_records.json")
    private val queueFile = File(appContext.filesDir, "radio_health_scanner_queue.json")
    private val historyFile = File(appContext.filesDir, "radio_health_scanner_history.json")

    fun loadSettings(): ScannerSettings {
        return ScannerSettings(
            mode = ScanMode.fromName(prefs.getString(KEY_MODE, ScanMode.STANDARD.name)),
            customDurationSeconds = prefs.getInt(KEY_CUSTOM_DURATION, 60).coerceIn(15, 300),
            target = ScanTarget.fromName(prefs.getString(KEY_TARGET, ScanTarget.UNVERIFIED.name)),
            selectedCategory = prefs.getString(KEY_SELECTED_CATEGORY, "All India Radio") ?: "All India Radio",
            concurrencyProfile = ConcurrencyProfile.fromName(
                prefs.getString(KEY_CONCURRENCY, ConcurrencyProfile.BALANCED.name)
            ),
            scheduleInterval = ScheduleInterval.fromName(
                prefs.getString(KEY_SCHEDULE, ScheduleInterval.MANUAL_ONLY.name)
            ),
            wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, true),
            lastScheduledScanAt = prefs.getLong(KEY_LAST_SCHEDULED_MS, 0L)
        )
    }

    fun saveSettings(settings: ScannerSettings) {
        prefs.edit()
            .putString(KEY_MODE, settings.mode.name)
            .putInt(KEY_CUSTOM_DURATION, settings.customDurationSeconds.coerceIn(15, 300))
            .putString(KEY_TARGET, settings.target.name)
            .putString(KEY_SELECTED_CATEGORY, settings.selectedCategory)
            .putString(KEY_CONCURRENCY, settings.concurrencyProfile.name)
            .putString(KEY_SCHEDULE, settings.scheduleInterval.name)
            .putBoolean(KEY_WIFI_ONLY, settings.wifiOnly)
            .putLong(KEY_LAST_SCHEDULED_MS, settings.lastScheduledScanAt)
            .apply()
    }

    fun loadRecords(): Map<Int, StationHealthRecord> {
        return try {
            if (!recordsFile.exists()) return emptyMap()
            val raw = recordsFile.readText(Charsets.UTF_8)
            val parsed = listMapAdapter.fromJson(raw) ?: return emptyMap()
            val map = LinkedHashMap<Int, StationHealthRecord>(parsed.size)
            for (item in parsed) {
                val sid = (item["stationId"] as? Number)?.toInt() ?: continue
                map[sid] = StationHealthRecord(
                    stationId = sid,
                    stationName = (item["stationName"] as? String).orEmpty(),
                    category = (item["category"] as? String).orEmpty(),
                    currentUrl = (item["currentUrl"] as? String).orEmpty(),
                    status = HealthScanStatus.fromName(item["status"] as? String),
                    connectionTimeMs = (item["connectionTimeMs"] as? Number)?.toLong() ?: 0L,
                    verifiedPlaybackSeconds = (item["verifiedPlaybackSeconds"] as? Number)?.toInt() ?: 0,
                    bufferingEvents = (item["bufferingEvents"] as? Number)?.toInt() ?: 0,
                    lastSuccessfulScanAt = (item["lastSuccessfulScanAt"] as? Number)?.toLong() ?: 0L,
                    lastFailedScanAt = (item["lastFailedScanAt"] as? Number)?.toLong() ?: 0L,
                    alternativeUrlsCount = (item["alternativeUrlsCount"] as? Number)?.toInt() ?: 0,
                    failureReason = (item["failureReason"] as? String).orEmpty(),
                    repairStatus = (item["repairStatus"] as? String).orEmpty().ifBlank { "None" },
                    scannedAt = (item["scannedAt"] as? Number)?.toLong() ?: 0L
                )
            }
            map
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load scanner records: ${e.message}")
            emptyMap()
        }
    }

    fun saveRecords(records: Map<Int, StationHealthRecord>) {
        try {
            val serialized = records.values.map { r ->
                mapOf(
                    "stationId" to r.stationId,
                    "stationName" to r.stationName,
                    "category" to r.category,
                    "currentUrl" to r.currentUrl,
                    "status" to r.status.name,
                    "connectionTimeMs" to r.connectionTimeMs,
                    "verifiedPlaybackSeconds" to r.verifiedPlaybackSeconds,
                    "bufferingEvents" to r.bufferingEvents,
                    "lastSuccessfulScanAt" to r.lastSuccessfulScanAt,
                    "lastFailedScanAt" to r.lastFailedScanAt,
                    "alternativeUrlsCount" to r.alternativeUrlsCount,
                    "failureReason" to r.failureReason,
                    "repairStatus" to r.repairStatus,
                    "scannedAt" to r.scannedAt
                )
            }
            atomicWrite(recordsFile, listMapAdapter.toJson(serialized))
        } catch (e: Exception) {
            Log.w(TAG, "Failed to save scanner records: ${e.message}")
        }
    }

    fun loadQueue(): PersistedScanQueue? {
        return try {
            if (!queueFile.exists()) return null
            val obj = mapAdapter.fromJson(queueFile.readText(Charsets.UTF_8)) ?: return null
            @Suppress("UNCHECKED_CAST")
            val remaining = (obj["remainingStationIds"] as? List<Number>)?.map { it.toInt() } ?: emptyList()
            @Suppress("UNCHECKED_CAST")
            val completed = (obj["completedStationIds"] as? List<Number>)?.map { it.toInt() } ?: emptyList()
            if (remaining.isEmpty()) return null
            PersistedScanQueue(
                remainingStationIds = remaining,
                completedStationIds = completed,
                totalQueued = (obj["totalQueued"] as? Number)?.toInt() ?: (remaining.size + completed.size),
                modeName = (obj["modeName"] as? String) ?: ScanMode.STANDARD.name,
                targetName = (obj["targetName"] as? String) ?: ScanTarget.ALL_STATIONS.name,
                durationPerStationSec = (obj["durationPerStationSec"] as? Number)?.toInt() ?: 60,
                categoryFilter = (obj["categoryFilter"] as? String).orEmpty(),
                sessionStartedAt = (obj["sessionStartedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                isPaused = (obj["isPaused"] as? Boolean) ?: true
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load persisted scan queue: ${e.message}")
            null
        }
    }

    fun saveQueue(queue: PersistedScanQueue?) {
        try {
            if (queue == null || queue.remainingStationIds.isEmpty()) {
                if (queueFile.exists()) queueFile.delete()
                return
            }
            val obj = mapOf(
                "remainingStationIds" to queue.remainingStationIds,
                "completedStationIds" to queue.completedStationIds,
                "totalQueued" to queue.totalQueued,
                "modeName" to queue.modeName,
                "targetName" to queue.targetName,
                "durationPerStationSec" to queue.durationPerStationSec,
                "categoryFilter" to queue.categoryFilter,
                "sessionStartedAt" to queue.sessionStartedAt,
                "isPaused" to queue.isPaused
            )
            atomicWrite(queueFile, mapAdapter.toJson(obj))
        } catch (e: Exception) {
            Log.w(TAG, "Failed to save scan queue: ${e.message}")
        }
    }

    fun loadHistory(): List<ScanSessionSummary> {
        return try {
            if (!historyFile.exists()) return emptyList()
            val parsed = listMapAdapter.fromJson(historyFile.readText(Charsets.UTF_8)) ?: return emptyList()
            parsed.mapNotNull { item ->
                val id = (item["id"] as? String) ?: return@mapNotNull null
                ScanSessionSummary(
                    id = id,
                    startedAt = (item["startedAt"] as? Number)?.toLong() ?: 0L,
                    endedAt = (item["endedAt"] as? Number)?.toLong() ?: 0L,
                    modeLabel = (item["modeLabel"] as? String).orEmpty(),
                    targetLabel = (item["targetLabel"] as? String).orEmpty(),
                    durationPerStationSec = (item["durationPerStationSec"] as? Number)?.toInt() ?: 60,
                    totalQueued = (item["totalQueued"] as? Number)?.toInt() ?: 0,
                    scannedCount = (item["scannedCount"] as? Number)?.toInt() ?: 0,
                    workingCount = (item["workingCount"] as? Number)?.toInt() ?: 0,
                    unstableCount = (item["unstableCount"] as? Number)?.toInt() ?: 0,
                    failedCount = (item["failedCount"] as? Number)?.toInt() ?: 0,
                    repairedCount = (item["repairedCount"] as? Number)?.toInt() ?: 0,
                    outcome = (item["outcome"] as? String).orEmpty()
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load scan history: ${e.message}")
            emptyList()
        }
    }

    fun saveHistory(history: List<ScanSessionSummary>) {
        try {
            val serialized = history.take(MAX_HISTORY_ENTRIES).map { h ->
                mapOf(
                    "id" to h.id,
                    "startedAt" to h.startedAt,
                    "endedAt" to h.endedAt,
                    "modeLabel" to h.modeLabel,
                    "targetLabel" to h.targetLabel,
                    "durationPerStationSec" to h.durationPerStationSec,
                    "totalQueued" to h.totalQueued,
                    "scannedCount" to h.scannedCount,
                    "workingCount" to h.workingCount,
                    "unstableCount" to h.unstableCount,
                    "failedCount" to h.failedCount,
                    "repairedCount" to h.repairedCount,
                    "outcome" to h.outcome
                )
            }
            atomicWrite(historyFile, listMapAdapter.toJson(serialized))
        } catch (e: Exception) {
            Log.w(TAG, "Failed to save scan history: ${e.message}")
        }
    }

    fun clearHistoryAndRecords(clearRecordsToo: Boolean = false) {
        if (historyFile.exists()) historyFile.delete()
        if (clearRecordsToo && recordsFile.exists()) recordsFile.delete()
    }

    private fun atomicWrite(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    companion object {
        private const val TAG = "ScannerPersistence"
        private const val PREFS_NAME = "wave_radio_health_scanner_prefs"
        private const val KEY_MODE = "scan_mode"
        private const val KEY_CUSTOM_DURATION = "custom_duration_sec"
        private const val KEY_TARGET = "scan_target"
        private const val KEY_SELECTED_CATEGORY = "selected_category"
        private const val KEY_CONCURRENCY = "concurrency_profile"
        private const val KEY_SCHEDULE = "schedule_interval"
        private const val KEY_WIFI_ONLY = "wifi_only"
        private const val KEY_LAST_SCHEDULED_MS = "last_scheduled_scan_ms"
        private const val MAX_HISTORY_ENTRIES = 40

        private val moshi = Moshi.Builder().build()
        private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        private val listMapType = Types.newParameterizedType(List::class.java, mapType)
        private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)
        private val listMapAdapter = moshi.adapter<List<Map<String, Any?>>>(listMapType)

        /**
         * Builds merged station health rows combining live stations with their latest scan records,
         * filtered according to [filter].
         */
        fun buildReportRows(
            stations: List<Station>,
            records: Map<Int, StationHealthRecord>,
            filter: ExportFilter
        ): List<StationHealthRecord> {
            val allRows = stations.map { st ->
                val existing = records[st.id]
                if (existing != null) {
                    existing.copy(
                        stationName = st.name,
                        category = st.category,
                        currentUrl = st.url,
                        alternativeUrlsCount = st.alternateUrls.size
                    )
                } else {
                    StationHealthRecord(
                        stationId = st.id,
                        stationName = st.name,
                        category = st.category,
                        currentUrl = st.url,
                        status = HealthScanStatus.fromStreamStatus(st.status),
                        lastSuccessfulScanAt = if (st.status.name == "VERIFIED_WORKING") st.lastVerifiedAt else 0L,
                        alternativeUrlsCount = st.alternateUrls.size,
                        failureReason = if (st.status.name != "VERIFIED_WORKING") st.lastStatusNote else "",
                        repairStatus = "None",
                        scannedAt = st.lastVerifiedAt
                    )
                }
            }

            return when (filter) {
                ExportFilter.ALL -> allRows
                ExportFilter.VERIFIED_WORKING -> allRows.filter { it.status == HealthScanStatus.VERIFIED_WORKING }
                ExportFilter.BROKEN -> allRows.filter { it.status.isFailure() }
                ExportFilter.REPAIRED -> allRows.filter { it.status == HealthScanStatus.AUTOMATICALLY_REPAIRED }
                ExportFilter.UNVERIFIED -> allRows.filter { it.status == HealthScanStatus.UNVERIFIED }
            }
        }

        fun buildExportJson(
            stations: List<Station>,
            records: Map<Int, StationHealthRecord>,
            filter: ExportFilter,
            generatedAtMs: Long = System.currentTimeMillis()
        ): String {
            val rows = buildReportRows(stations, records, filter)
            val payload = mapOf(
                "app" to "Wave Radio Health Scanner",
                "filter" to filter.label,
                "generatedAt" to formatIsoTimestamp(generatedAtMs),
                "totalExported" to rows.size,
                "stations" to rows.map { r ->
                    mapOf(
                        "stationId" to r.stationId,
                        "stationName" to r.stationName,
                        "category" to r.category,
                        "url" to r.currentUrl,
                        "status" to r.status.label,
                        "connectionTimeMs" to r.connectionTimeMs,
                        "verifiedPlaybackSeconds" to r.verifiedPlaybackSeconds,
                        "bufferingEvents" to r.bufferingEvents,
                        "lastSuccessfulScan" to formatIsoTimestamp(r.lastSuccessfulScanAt),
                        "lastFailedScan" to formatIsoTimestamp(r.lastFailedScanAt),
                        "alternativeUrlsCount" to r.alternativeUrlsCount,
                        "failureReason" to r.failureReason,
                        "repairStatus" to r.repairStatus
                    )
                }
            )
            return mapAdapter.indent("  ").toJson(payload)
        }

        fun buildExportCsv(
            stations: List<Station>,
            records: Map<Int, StationHealthRecord>,
            filter: ExportFilter
        ): String {
            val rows = buildReportRows(stations, records, filter)
            val sb = StringBuilder()
            sb.appendLine(
                "station_id,station_name,category,stream_url,status,connection_time_ms," +
                    "verified_playback_seconds,buffering_events,last_successful_scan," +
                    "last_failed_scan,alternative_urls_count,failure_reason,repair_status"
            )
            for (r in rows) {
                sb.append(r.stationId).append(',')
                sb.append(csvEscape(r.stationName)).append(',')
                sb.append(csvEscape(r.category)).append(',')
                sb.append(csvEscape(r.currentUrl)).append(',')
                sb.append(csvEscape(r.status.label)).append(',')
                sb.append(r.connectionTimeMs).append(',')
                sb.append(r.verifiedPlaybackSeconds).append(',')
                sb.append(r.bufferingEvents).append(',')
                sb.append(csvEscape(formatIsoTimestamp(r.lastSuccessfulScanAt))).append(',')
                sb.append(csvEscape(formatIsoTimestamp(r.lastFailedScanAt))).append(',')
                sb.append(r.alternativeUrlsCount).append(',')
                sb.append(csvEscape(r.failureReason)).append(',')
                sb.append(csvEscape(r.repairStatus)).append('\n')
            }
            return sb.toString()
        }

        private fun csvEscape(raw: String): String {
            val clean = raw.replace("\r", " ").replace("\n", " ")
            return if (clean.contains(',') || clean.contains('"')) {
                "\"${clean.replace("\"", "\"\"")}\""
            } else {
                clean
            }
        }

        fun formatIsoTimestamp(epochMs: Long): String {
            if (epochMs <= 0L) return ""
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            return fmt.format(Date(epochMs))
        }
    }
}
