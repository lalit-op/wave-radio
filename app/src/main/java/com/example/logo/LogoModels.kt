package com.example.logo

/**
 * Authentic verification state of a station's display picture.
 * Strictly separates genuine official/verified station logos from generated fallback artwork.
 */
enum class LogoStatus(val label: String) {
    VERIFIED_OFFICIAL("Verified"),
    REPAIRED("Repaired"),
    MISSING("Missing"),
    BROKEN("Broken"),
    MISMATCHED_PLACEHOLDER("Mismatched"),
    FALLBACK_ARTWORK("Fallback");

    fun isHealthyAuthentic(): Boolean = this == VERIFIED_OFFICIAL || this == REPAIRED
    fun needsRepair(): Boolean = this == MISSING || this == BROKEN || this == MISMATCHED_PLACEHOLDER

    companion object {
        fun fromWire(value: String?): LogoStatus {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: MISSING
        }
    }
}

/**
 * Attribution source for each station logo so usage rights and provenance are always tracked.
 */
enum class LogoSource(val label: String) {
    EXISTING_VERIFIED("Existing Verified"),
    OFFICIAL_BROADCASTER("Official Broadcaster"),
    AKASHVANI_OFFICIAL("Akashvani / Prasar Bharati"),
    RADIO_BROWSER("Radio Browser API"),
    WIKIMEDIA_COMMONS("Wikimedia Commons"),
    PUBLIC_DIRECTORY("Public Radio Directory"),
    GENERATED_FALLBACK("Generated Fallback (Not Official)");

    companion object {
        fun fromWire(value: String?): LogoSource {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: EXISTING_VERIFIED
        }
    }
}

data class StationLogoRecord(
    val stationId: Int,
    val resolvedLogoUrl: String,
    val status: LogoStatus,
    val source: LogoSource,
    val attribution: String = "",
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val mimeType: String = "",
    val lastCheckedAt: Long = 0L,
    val failureReason: String = ""
)

data class LogoManagerSettings(
    val autoLogoUpdates: Boolean = true,
    val wifiOnlyDownloads: Boolean = false
)

data class LogoAuditResult(
    val stationId: Int,
    val status: LogoStatus,
    val reason: String = ""
)

data class LogoValidationOutcome(
    val isValid: Boolean,
    val finalUrl: String,
    val mimeType: String = "",
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val byteSize: Int = 0,
    val failureReason: String = ""
)

data class LogoDiscoveryResult(
    val found: Boolean,
    val url: String = "",
    val source: LogoSource = LogoSource.GENERATED_FALLBACK,
    val attribution: String = "",
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val mimeType: String = "",
    val failureReason: String = ""
)

data class LogoManagerDashboardState(
    val isScanning: Boolean = false,
    val scanModeLabel: String = "",
    val progressDone: Int = 0,
    val progressTotal: Int = 0,
    val currentStationName: String = "",
    val statusBanner: String = "Ready to audit and optimize station logos",
    val totalStations: Int = 0,
    val correctCount: Int = 0,
    val missingCount: Int = 0,
    val brokenOrMismatchedCount: Int = 0,
    val repairedCount: Int = 0,
    val fallbackCount: Int = 0,
    val cachedDiskBytes: Long = 0L,
    val settings: LogoManagerSettings = LogoManagerSettings(),
    val lastRunAt: Long = 0L
) {
    val progressPercent: Int
        get() = if (progressTotal > 0) ((progressDone * 100) / progressTotal).coerceIn(0, 100) else 0
}
