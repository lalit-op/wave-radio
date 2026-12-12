package com.example.data

enum class StreamStatus(val label: String) {
    VERIFIED_WORKING("Verified working"),
    UNVERIFIED("Unverified"),
    CONNECTING("Connecting"),
    TEMPORARILY_UNAVAILABLE("Temporarily unavailable"),
    UNSUPPORTED("Unsupported"),
    PLAYBACK_FAILED("Playback failed");

    companion object {
        fun fromWire(value: String?): StreamStatus {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
                ?: UNVERIFIED
        }
    }
}

data class Station(
    val id: Int,
    val name: String,
    val slogan: String = "",
    val location: String = "India",
    val url: String,
    val logo: String,
    val color: String = "#00F0FF",
    val category: String,
    val isPopular: Boolean = false,
    val isTrending: Boolean = false,
    val isFavorite: Boolean = false,
    val image: String = logo, // Backward compatibility
    val language: String = "",
    val alternateUrls: List<String> = emptyList(),
    val stableKey: String = "",
    val isDynamicAir: Boolean = false,
    val epgId: String = "",
    val epgUrl: String = "",
    val formatHint: String = "",
    val source: String = "existing", // "existing", "master_import", "akashvani"
    val status: StreamStatus = StreamStatus.UNVERIFIED,
    val lastVerifiedAt: Long = 0L,
    val lastStatusNote: String = ""
) {
    /**
     * Returns ordered, deduplicated streaming URLs with primary URL first,
     * followed by HTTPS alternates before HTTP alternates.
     */
    fun allCandidateUrls(): List<String> {
        val ordered = LinkedHashSet<String>()
        if (url.isNotBlank()) ordered.add(url.trim())
        val httpsAlts = alternateUrls.filter { it.trim().startsWith("https://", ignoreCase = true) }
        val otherAlts = alternateUrls.filterNot { it.trim().startsWith("https://", ignoreCase = true) }
        httpsAlts.forEach { if (it.isNotBlank()) ordered.add(it.trim()) }
        otherAlts.forEach { if (it.isNotBlank()) ordered.add(it.trim()) }
        return ordered.toList()
    }
}

data class ImportReport(
    val totalUniqueBundled: Int = 0,
    val existingRetained: Int = 0,
    val newlyImported: Int = 0,
    val duplicatesMerged: Int = 0,
    val brokenUrlsRepaired: Int = 0,
    val verifiedAtImport: Int = 0,
    val unverifiedAtImport: Int = 0,
    val temporarilyUnavailableAtImport: Int = 0,
    val dynamicAirCandidatesBundled: Int = 0,
    val idRedirects: Map<Int, Int> = emptyMap(),
    val generatedAt: Long = 0L
)

data class StationSyncDiagnostics(
    val totalUniqueStations: Int = 0,
    val existingRetained: Int = 0,
    val newlyImported: Int = 0,
    val duplicatesMerged: Int = 0,
    val brokenUrlsRepaired: Int = 0,
    val dynamicAirStations: Int = 0,
    val verifiedWorkingStations: Int = 0,
    val unverifiedStations: Int = 0,
    val temporarilyUnavailableStations: Int = 0,
    val lastAirSyncAt: Long = 0L,
    val airUpstreamCount: Int = 0,
    val isSyncingAir: Boolean = false,
    val lastAirSyncError: String? = null,
    val isVerifyingBatch: Boolean = false,
    val verificationProgressText: String = ""
)
