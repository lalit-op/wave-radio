package com.example.data

import kotlin.math.abs

data class AkashvaniMergeOutcome(
    val stations: List<Station>,
    val updatedExistingCount: Int,
    val addedNewAirCount: Int,
    val repairedCount: Int
)

/**
 * Pure, deterministic station comparison & merging engine.
 * Combines SOURCE 1 (existing) + SOURCE 2 (master import) + SOURCE 3 (dynamic Akashvani).
 * Preserves existing IDs, favorites, logos, and history while preventing duplicate stations.
 */
object StationMerger {

    private val NON_ASCII_PARENS = Regex("\\([^)]*[^\\x00-\\x7F][^)]*\\)")
    private val NON_ALNUM = Regex("[^a-z0-9\\s]")
    private val MULTI_SPACE = Regex("\\s+")

    fun normalizeKey(value: String): String {
        val noIndicParens = NON_ASCII_PARENS.replace(value.lowercase().trim(), " ")
        val alnum = NON_ALNUM.replace(noIndicParens, " ")
        return MULTI_SPACE.replace(alnum, " ").trim()
    }

    /**
     * Generates normalized comparison tokens for AIR / Akashvani matching while
     * preserving city/regional specificity (e.g., "FM Gold Mumbai" != "FM Gold Delhi").
     */
    fun buildAirMatchKeys(name: String, state: String = ""): Set<String> {
        val keys = mutableSetOf<String>()
        val norm = normalizeKey(name)
        if (norm.isBlank()) return keys
        keys.add(norm)

        // Strip common AIR/Akashvani prefixes so "AIR Raagam" matches "Raagam" and "Akashvani Pune" matches "AIR Pune"
        val strippedPrefix = norm
            .removePrefix("all india radio ")
            .removePrefix("akashvani ")
            .removePrefix("aakashvani ")
            .removePrefix("air ")
            .trim()
        if (strippedPrefix.length >= 3) {
            keys.add(strippedPrefix)
            keys.add("air $strippedPrefix")
            keys.add("akashvani $strippedPrefix")
        }

        // Canonical national service aliases
        when (strippedPrefix) {
            "vividh bharati", "vividh bharati fm", "vividh bharati national" -> {
                keys.add("vividh bharati")
            }
            "fm gold", "fm gold delhi", "delhi fm gold" -> {
                keys.add("fm gold delhi")
                keys.add("air fm gold")
            }
            "fm rainbow", "fm rainbow delhi", "delhi fm rainbow" -> {
                keys.add("fm rainbow delhi")
                keys.add("air fm rainbow")
            }
            "indraprastha", "indraprastha delhi" -> {
                keys.add("air indraprastha")
                keys.add("indraprastha")
            }
            "raagam", "air raagam" -> {
                keys.add("raagam")
                keys.add("air raagam")
            }
            "live news 24x7", "air news", "news on air", "all india radio live" -> {
                keys.add("live news 24x7")
            }
        }

        // Handle "City FM Rainbow" <-> "FM Rainbow City"
        if (strippedPrefix.endsWith(" fm rainbow")) {
            val city = strippedPrefix.removeSuffix(" fm rainbow").trim()
            if (city.isNotBlank()) keys.add("fm rainbow $city")
        } else if (strippedPrefix.startsWith("fm rainbow ")) {
            val city = strippedPrefix.removePrefix("fm rainbow ").trim()
            if (city.isNotBlank()) keys.add("$city fm rainbow")
        }
        if (strippedPrefix.endsWith(" fm gold")) {
            val city = strippedPrefix.removeSuffix(" fm gold").trim()
            if (city.isNotBlank()) keys.add("fm gold $city")
        } else if (strippedPrefix.startsWith("fm gold ")) {
            val city = strippedPrefix.removePrefix("fm gold ").trim()
            if (city.isNotBlank()) keys.add("$city fm gold")
        }

        val normState = normalizeKey(state)
        if (normState.isNotBlank() && normState != "national" && strippedPrefix.isNotBlank()) {
            keys.add("$strippedPrefix $normState")
        }
        return keys
    }

    /**
     * Generates a stable, deterministic positive Int ID in [100_000, 999_999]
     * from a station's stableKey so newly added dynamic AIR stations keep
     * identical IDs across restarts (preserving user favorites and history).
     */
    fun deterministicAirId(stableKey: String, usedIds: Set<Int>): Int {
        var hash = 0
        for (ch in stableKey) {
            hash = 31 * hash + ch.code
        }
        var candidate = 100_000 + (abs(hash) % 899_999)
        while (candidate in usedIds) {
            candidate = 100_000 + ((candidate - 100_000 + 1) % 899_999)
        }
        return candidate
    }

    /**
     * Merges live Akashvani entries into the unified station list:
     * - Prioritizes the latest dynamically retrieved Akashvani URL over outdated hardcoded AIR URLs.
     * - Preserves original station IDs, logos, favorites, and listening history.
     * - Never creates duplicate AIR stations when streaming URLs change.
     * - Automatically adds newly published Akashvani stations.
     */
    fun mergeAkashvaniIntoStations(
        baseStations: List<Station>,
        akashvaniEntries: List<AkashvaniEntry>
    ): AkashvaniMergeOutcome {
        if (akashvaniEntries.isEmpty()) {
            return AkashvaniMergeOutcome(baseStations, 0, 0, 0)
        }

        val mutableList = baseStations.toMutableList()
        val usedIds = mutableList.map { it.id }.toMutableSet()

        // Indexes for fast O(1) lookup against existing/imported AIR stations
        val byStableKey = HashMap<String, Int>()
        val byEpgId = HashMap<String, Int>()
        val byAirKey = HashMap<String, MutableList<Int>>()

        mutableList.forEachIndexed { idx, station ->
            if (station.stableKey.isNotBlank()) byStableKey[station.stableKey] = idx
            if (station.epgId.isNotBlank()) byEpgId[station.epgId] = idx
            if (station.isDynamicAir ||
                station.category.contains("All India", ignoreCase = true) ||
                station.category.equals("AIR", ignoreCase = true)
            ) {
                buildAirMatchKeys(station.name, station.location).forEach { key ->
                    byAirKey.getOrPut(key) { mutableListOf() }.add(idx)
                }
            }
        }

        var updatedExisting = 0
        var addedNew = 0
        var repaired = 0
        val matchedIndices = HashSet<Int>()

        for (entry in akashvaniEntries) {
            var matchIdx: Int? = byStableKey[entry.stableKey]
            if (matchIdx == null && entry.epgId.isNotBlank()) {
                matchIdx = byEpgId[entry.epgId]
            }
            if (matchIdx == null) {
                val entryKeys = buildAirMatchKeys(entry.name, entry.state)
                for (key in entryKeys) {
                    val candidates = byAirKey[key]
                    if (!candidates.isNullOrEmpty()) {
                        matchIdx = candidates.firstOrNull { it !in matchedIndices } ?: candidates.first()
                        break
                    }
                }
            }

            if (matchIdx != null) {
                val existing = mutableList[matchIdx]
                matchedIndices.add(matchIdx)

                val urlChanged = !existing.url.equals(entry.streamUrl, ignoreCase = true)
                val wasBrokenOrOutdated = existing.status == StreamStatus.TEMPORARILY_UNAVAILABLE ||
                    existing.status == StreamStatus.PLAYBACK_FAILED ||
                    existing.url.contains("bitgravity.com", ignoreCase = true)

                val newAlts = LinkedHashSet<String>()
                // Keep existing alternate URLs plus previous primary URL as fallback
                if (urlChanged && existing.url.isNotBlank()) {
                    newAlts.add(existing.url)
                }
                existing.alternateUrls.forEach { alt ->
                    if (!alt.equals(entry.streamUrl, ignoreCase = true)) {
                        newAlts.add(alt)
                    }
                }

                val updatedStatus = if (urlChanged && wasBrokenOrOutdated) {
                    StreamStatus.UNVERIFIED
                } else {
                    existing.status
                }
                val updatedNote = if (urlChanged) {
                    "Updated via live Akashvani GitHub sync"
                } else {
                    existing.lastStatusNote
                }

                val updatedStation = existing.copy(
                    url = entry.streamUrl,
                    alternateUrls = newAlts.toList(),
                    isDynamicAir = true,
                    epgId = entry.epgId.ifBlank { existing.epgId },
                    epgUrl = entry.epgUrl.ifBlank { existing.epgUrl },
                    language = entry.language.ifBlank { existing.language },
                    location = formatLocation(entry.state, existing.location),
                    formatHint = if (entry.streamUrl.contains(".m3u8", ignoreCase = true)) "HLS" else existing.formatHint,
                    status = updatedStatus,
                    lastStatusNote = updatedNote
                )
                mutableList[matchIdx] = updatedStation
                byStableKey[entry.stableKey] = matchIdx
                if (entry.epgId.isNotBlank()) byEpgId[entry.epgId] = matchIdx

                updatedExisting++
                if (urlChanged && wasBrokenOrOutdated) {
                    repaired++
                }
            } else {
                // Newly published Akashvani station
                val newId = deterministicAirId(entry.stableKey, usedIds)
                usedIds.add(newId)

                val displayName = if (entry.name.startsWith("AIR ", ignoreCase = true) ||
                    entry.name.startsWith("Akashvani", ignoreCase = true) ||
                    entry.name.contains("Vividh Bharati", ignoreCase = true) ||
                    entry.name.contains("FM Gold", ignoreCase = true) ||
                    entry.name.contains("FM Rainbow", ignoreCase = true) ||
                    entry.name.contains("Live News", ignoreCase = true)
                ) {
                    entry.name
                } else {
                    "Akashvani ${entry.name}"
                }

                val isNews = entry.name.contains("news", ignoreCase = true)
                val formattedLoc = formatLocation(entry.state, "India")
                val sloganText = buildString {
                    append("All India Radio")
                    if (entry.state.isNotBlank() && !entry.state.equals("NATIONAL", ignoreCase = true)) {
                        append(" • ")
                        append(titleCase(entry.state))
                    } else {
                        append(" • National Service")
                    }
                    if (entry.language.isNotBlank()) {
                        append(" • ")
                        append(entry.language)
                    }
                }

                val newStation = Station(
                    id = newId,
                    name = displayName,
                    slogan = sloganText,
                    location = formattedLoc,
                    url = entry.streamUrl,
                    logo = "",
                    color = if (isNews) "#FF1744" else "#FF7A00",
                    category = if (isNews) "News" else "All India Radio",
                    isPopular = entry.state.equals("NATIONAL", ignoreCase = true),
                    isTrending = false,
                    isFavorite = false,
                    image = "",
                    language = entry.language.ifBlank { "Hindi" },
                    alternateUrls = emptyList(),
                    stableKey = entry.stableKey,
                    isDynamicAir = true,
                    epgId = entry.epgId,
                    epgUrl = entry.epgUrl,
                    formatHint = if (entry.streamUrl.contains(".m3u8", ignoreCase = true)) "HLS" else "STREAM",
                    source = "akashvani",
                    status = StreamStatus.UNVERIFIED,
                    lastVerifiedAt = 0L,
                    lastStatusNote = "Synced live from Akashvani GitHub"
                )
                mutableList.add(newStation)
                val newIdx = mutableList.lastIndex
                byStableKey[entry.stableKey] = newIdx
                if (entry.epgId.isNotBlank()) byEpgId[entry.epgId] = newIdx
                addedNew++
            }
        }

        return AkashvaniMergeOutcome(
            stations = mutableList,
            updatedExistingCount = updatedExisting,
            addedNewAirCount = addedNew,
            repairedCount = repaired
        )
    }

    private fun formatLocation(state: String, fallback: String): String {
        val cleaned = state.trim()
        if (cleaned.isBlank()) return fallback.ifBlank { "India" }
        if (cleaned.equals("NATIONAL", ignoreCase = true)) return "National, India"
        return "${titleCase(cleaned)}, India"
    }

    private fun titleCase(text: String): String {
        return text.lowercase()
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { it.uppercase() }
            }
    }
}
