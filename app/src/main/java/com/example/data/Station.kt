package com.example.data

import androidx.compose.runtime.Immutable

@Immutable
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

@Immutable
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

/**
 * Precomputed, allocation-free search & category index for 1,496+ radio stations.
 * Built once per unique station list snapshot so live search, language filtering,
 * category chips, and sorting avoid per-station lowercase(), Regex, and List allocations.
 */
class StationSearchIndex private constructor(
    val sourceStations: List<Station>,
    val entries: List<IndexedStation>
) {
    class IndexedStation(val station: Station) {
        val nameLower: String = station.name.lowercase()
        val catLower: String = station.category.lowercase()
        val langLower: String = station.language.lowercase()
        val locLower: String = station.location.lowercase()
        val sloganLower: String = station.slogan.lowercase()
        val epgLower: String = station.epgId.lowercase()

        val isAirCategory: Boolean = station.isDynamicAir ||
            catLower == "air" ||
            catLower.contains("all india") ||
            nameLower.contains("akashvani")

        val isMusicCategory: Boolean = !catLower.contains("news") && !catLower.contains("talk")

        val isFmCategory: Boolean = nameLower.contains("fm") ||
            catLower.contains("fm") ||
            sloganLower.contains("fm")

        val isBollywoodCategory: Boolean = catLower.contains("bollywood") || nameLower.contains("bollywood")

        val isHindiCategory: Boolean = catLower.contains("hindi") ||
            langLower.contains("hindi") ||
            catLower.contains("bollywood")

        val isRegionalCategory: Boolean = catLower == "regional radio" ||
            REGIONAL_KEYWORDS.any { kw -> catLower.contains(kw) || langLower.contains(kw) }

        val isRetroCategory: Boolean = catLower.contains("retro") ||
            catLower.contains("classic") ||
            catLower.contains("evergreen") ||
            nameLower.contains("retro") ||
            nameLower.contains("90s") ||
            nameLower.contains("80s") ||
            nameLower.contains("70s") ||
            nameLower.contains("old")

        val isDevotionalCategory: Boolean = catLower.contains("devotional") ||
            catLower.contains("bhakt") ||
            nameLower.contains("bhakti") ||
            nameLower.contains("gurbani") ||
            nameLower.contains("shabad")

        val isClassicalCategory: Boolean = catLower.contains("classical") ||
            nameLower.contains("classical") ||
            nameLower.contains("raagam") ||
            nameLower.contains("carnatic") ||
            nameLower.contains("hindustani") ||
            nameLower.contains("ghazal")

        val isInternationalCategory: Boolean = catLower.contains("international") ||
            catLower.contains("english") ||
            nameLower.contains("bbc") ||
            nameLower.contains("international") ||
            (!locLower.contains("india") && locLower.isNotBlank())

        val isNewsCategory: Boolean = catLower.contains("news") || nameLower.contains("news")

        fun matchesTokenLower(tokenLower: String): Boolean {
            return nameLower.contains(tokenLower) ||
                langLower.contains(tokenLower) ||
                catLower.contains(tokenLower) ||
                locLower.contains(tokenLower) ||
                sloganLower.contains(tokenLower) ||
                epgLower.contains(tokenLower)
        }

        fun matchesLanguageLower(langLowerTarget: String): Boolean {
            return langLower == langLowerTarget ||
                catLower.contains(langLowerTarget) ||
                nameLower.contains(langLowerTarget)
        }
    }

    fun filterByLanguageAndQuery(selectedLanguage: String, query: String): List<Station> {
        val langLowerTarget = selectedLanguage.trim().lowercase()
        val applyLanguage = langLowerTarget.isNotEmpty() && langLowerTarget != "all"
        val queryTokens = tokenizeLower(query)
        if (!applyLanguage && queryTokens.isEmpty()) return sourceStations

        val result = ArrayList<Station>(minOf(entries.size, 256))
        for (i in 0 until entries.size) {
            val entry = entries[i]
            if (applyLanguage && !entry.matchesLanguageLower(langLowerTarget)) continue
            var matchesAll = true
            for (t in 0 until queryTokens.size) {
                if (!entry.matchesTokenLower(queryTokens[t])) {
                    matchesAll = false
                    break
                }
            }
            if (matchesAll) result.add(entry.station)
        }
        return result
    }

    companion object {
        private val REGIONAL_KEYWORDS = arrayOf(
            "tamil", "telugu", "malayalam", "marathi", "bengali", "bangla",
            "gujarati", "kannada", "bhojpuri", "north east", "assamese", "odia"
        )

        @Volatile
        private var cachedStationsRef: List<Station>? = null

        @Volatile
        private var cachedIndex: StationSearchIndex? = null

        fun build(stations: List<Station>): StationSearchIndex {
            val entries = ArrayList<IndexedStation>(stations.size)
            for (i in 0 until stations.size) {
                entries.add(IndexedStation(stations[i]))
            }
            return StationSearchIndex(stations, entries)
        }

        fun getOrBuild(stations: List<Station>): StationSearchIndex {
            val existingRef = cachedStationsRef
            val existingIdx = cachedIndex
            if (existingRef === stations && existingIdx != null && existingIdx.entries.size == stations.size) {
                return existingIdx
            }
            val built = build(stations)
            cachedStationsRef = stations
            cachedIndex = built
            return built
        }

        fun tokenizeLower(rawQuery: String): List<String> {
            val trimmed = rawQuery.trim()
            if (trimmed.isEmpty()) return emptyList()
            val lower = trimmed.lowercase()
            val tokens = ArrayList<String>(4)
            var start = -1
            for (i in 0 until lower.length) {
                if (lower[i].isWhitespace()) {
                    if (start >= 0) {
                        tokens.add(lower.substring(start, i))
                        start = -1
                    }
                } else if (start < 0) {
                    start = i
                }
            }
            if (start >= 0) {
                tokens.add(lower.substring(start))
            }
            return tokens
        }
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
    val lastAirHttpCode: Int = 0,
    val lastFetchedAirStationName: String = "",
    val lastFetchedAirUrl: String = "",
    val lastFetchedAirEpgId: String = "",
    val lastPlaybackFailureStation: String = "",
    val lastPlaybackFailureUrl: String = "",
    val lastPlaybackFailureReason: String = "",
    val lastPlaybackFailureAt: Long = 0L,
    val isVerifyingBatch: Boolean = false,
    val verificationProgressText: String = ""
)
