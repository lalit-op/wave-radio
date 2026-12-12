package com.example.scanner

import com.example.data.StreamStatus

enum class HealthScanStatus(val label: String) {
    VERIFIED_WORKING("Verified Working"),
    UNSTABLE("Unstable"),
    TEMPORARILY_UNAVAILABLE("Temporarily Unavailable"),
    BROKEN_URL("Broken URL"),
    UNSUPPORTED_FORMAT("Unsupported Format"),
    NETWORK_RESTRICTED("Network Restricted"),
    UNVERIFIED("Unverified"),
    CURRENTLY_SCANNING("Currently Scanning"),
    AUTOMATICALLY_REPAIRED("Automatically Repaired");

    fun isFailure(): Boolean = when (this) {
        TEMPORARILY_UNAVAILABLE, BROKEN_URL, UNSUPPORTED_FORMAT, NETWORK_RESTRICTED -> true
        else -> false
    }

    fun isHealthy(): Boolean = this == VERIFIED_WORKING || this == AUTOMATICALLY_REPAIRED

    fun toStreamStatus(): StreamStatus = when (this) {
        VERIFIED_WORKING, AUTOMATICALLY_REPAIRED, UNSTABLE -> StreamStatus.VERIFIED_WORKING
        TEMPORARILY_UNAVAILABLE, NETWORK_RESTRICTED -> StreamStatus.TEMPORARILY_UNAVAILABLE
        BROKEN_URL -> StreamStatus.PLAYBACK_FAILED
        UNSUPPORTED_FORMAT -> StreamStatus.UNSUPPORTED
        CURRENTLY_SCANNING -> StreamStatus.CONNECTING
        UNVERIFIED -> StreamStatus.UNVERIFIED
    }

    companion object {
        fun fromName(raw: String?): HealthScanStatus {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNVERIFIED
        }

        fun fromStreamStatus(status: StreamStatus): HealthScanStatus = when (status) {
            StreamStatus.VERIFIED_WORKING -> VERIFIED_WORKING
            StreamStatus.UNVERIFIED -> UNVERIFIED
            StreamStatus.CONNECTING -> CURRENTLY_SCANNING
            StreamStatus.TEMPORARILY_UNAVAILABLE -> TEMPORARILY_UNAVAILABLE
            StreamStatus.UNSUPPORTED -> UNSUPPORTED_FORMAT
            StreamStatus.PLAYBACK_FAILED -> BROKEN_URL
        }
    }
}

enum class ScanMode(
    val label: String,
    val defaultDurationSeconds: Int,
    val description: String
) {
    QUICK("Quick Scan", 45, "45s uninterrupted audio decoding"),
    STANDARD("Standard Scan", 60, "60s playback stability & buffering check"),
    DEEP("Deep Scan", 120, "120s long-duration stability & alternate repair"),
    CUSTOM("Custom Scan", 60, "Custom duration & target selection");

    companion object {
        fun fromName(raw: String?): ScanMode {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: STANDARD
        }
    }
}

enum class ScanTarget(val label: String) {
    ALL_STATIONS("Scan All Stations"),
    SELECTED_STATIONS("Scan Selected Stations"),
    BY_CATEGORY("Scan by Category"),
    UNVERIFIED("Scan Unverified Stations"),
    FAILED("Scan Failed Stations"),
    AIR_STATIONS("Scan AIR Stations"),
    FM_AND_MUSIC("Scan FM & Music Stations");

    companion object {
        fun fromName(raw: String?): ScanTarget {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNVERIFIED
        }
    }
}

enum class ConcurrencyProfile(
    val label: String,
    val maxConcurrent: Int,
    val subtitle: String
) {
    BATTERY_SAVER("Battery Saver", 1, "1 stream at a time"),
    BALANCED("Balanced", 3, "3 streams simultaneously"),
    PERFORMANCE("Performance", 5, "5 streams simultaneously"),
    ADVANCED("Advanced", 10, "Up to 10 streams (adaptive)");

    companion object {
        fun fromName(raw: String?): ConcurrencyProfile {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: BALANCED
        }
    }
}

enum class ScheduleInterval(val label: String, val intervalMs: Long) {
    MANUAL_ONLY("Manual only", 0L),
    EVERY_24_HOURS("Every 24 hours", 24L * 60L * 60L * 1000L),
    EVERY_3_DAYS("Every 3 days", 3L * 24L * 60L * 60L * 1000L),
    EVERY_7_DAYS("Every 7 days", 7L * 24L * 60L * 60L * 1000L);

    companion object {
        fun fromName(raw: String?): ScheduleInterval {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MANUAL_ONLY
        }
    }
}

enum class ExportFilter(val label: String) {
    ALL("All Stations"),
    VERIFIED_WORKING("Verified Working"),
    BROKEN("Broken & Failed"),
    REPAIRED("Automatically Repaired"),
    UNVERIFIED("Unverified")
}

enum class ExportFormat(val label: String, val mimeType: String, val extension: String) {
    JSON("JSON", "application/json", "json"),
    CSV("CSV", "text/csv", "csv")
}

data class StationHealthRecord(
    val stationId: Int,
    val stationName: String,
    val category: String,
    val currentUrl: String,
    val status: HealthScanStatus,
    val connectionTimeMs: Long = 0L,
    val verifiedPlaybackSeconds: Int = 0,
    val bufferingEvents: Int = 0,
    val lastSuccessfulScanAt: Long = 0L,
    val lastFailedScanAt: Long = 0L,
    val alternativeUrlsCount: Int = 0,
    val failureReason: String = "",
    val repairStatus: String = "None",
    val scannedAt: Long = System.currentTimeMillis()
)

data class ActiveStationProbe(
    val stationId: Int,
    val stationName: String,
    val phase: String,
    val elapsedPlaybackSeconds: Int,
    val targetPlaybackSeconds: Int,
    val bufferingEvents: Int
)

data class ScanSessionSummary(
    val id: String,
    val startedAt: Long,
    val endedAt: Long,
    val modeLabel: String,
    val targetLabel: String,
    val durationPerStationSec: Int,
    val totalQueued: Int,
    val scannedCount: Int,
    val workingCount: Int,
    val unstableCount: Int,
    val failedCount: Int,
    val repairedCount: Int,
    val outcome: String
)

data class PersistedScanQueue(
    val remainingStationIds: List<Int>,
    val completedStationIds: List<Int>,
    val totalQueued: Int,
    val modeName: String,
    val targetName: String,
    val durationPerStationSec: Int,
    val categoryFilter: String,
    val sessionStartedAt: Long,
    val isPaused: Boolean
)

data class ScannerSettings(
    val mode: ScanMode = ScanMode.STANDARD,
    val customDurationSeconds: Int = 60,
    val target: ScanTarget = ScanTarget.UNVERIFIED,
    val selectedCategory: String = "All India Radio",
    val concurrencyProfile: ConcurrencyProfile = ConcurrencyProfile.BALANCED,
    val scheduleInterval: ScheduleInterval = ScheduleInterval.MANUAL_ONLY,
    val wifiOnly: Boolean = true,
    val lastScheduledScanAt: Long = 0L
) {
    fun effectiveDurationSeconds(): Int = when (mode) {
        ScanMode.QUICK -> 45
        ScanMode.STANDARD -> 60
        ScanMode.DEEP -> 120
        ScanMode.CUSTOM -> customDurationSeconds.coerceIn(15, 300)
    }
}

data class ScannerDashboardState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val hasResumableQueue: Boolean = false,
    val settings: ScannerSettings = ScannerSettings(),
    val effectiveConcurrency: Int = ConcurrencyProfile.BALANCED.maxConcurrent,
    val throttleNote: String = "",
    val totalStations: Int = 0,
    val totalQueued: Int = 0,
    val stationsScanned: Int = 0,
    val remainingStations: Int = 0,
    val workingStations: Int = 0,
    val unstableStations: Int = 0,
    val failedStations: Int = 0,
    val unverifiedStations: Int = 0,
    val repairedStations: Int = 0,
    val stationsPerMinute: Double = 0.0,
    val estimatedRemainingSeconds: Long = 0L,
    val overallProgressPercent: Int = 0,
    val activeScans: List<ActiveStationProbe> = emptyList(),
    val statusBanner: String = "Ready to scan",
    val history: List<ScanSessionSummary> = emptyList(),
    val records: Map<Int, StationHealthRecord> = emptyMap()
)
