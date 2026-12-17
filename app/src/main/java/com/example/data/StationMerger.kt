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
 *
 * Guarantees:
 * - Matches upstream Akashvani stations by unique EPG ID first wherever available.
 * - Uses the exact current stream_url returned by GitHub without allowing outdated bundled URLs to override it.
 * - Never merges different regional AIR stations (strict EPG ID + regional/service isolation).
 * - Preserves existing IDs, logos, favorites, and non-AIR channels.
 */
object StationMerger {

    private val NON_ASCII_PARENS = Regex("\\([^)]*[^\\x00-\\x7F][^)]*\\)")
    private val NON_ALNUM = Regex("[^a-z0-9\\s]")
    private val MULTI_SPACE = Regex("\\s+")
    private val BITRATE_SUFFIX = Regex("\\b\\d{2,3}\\s*kbps\\b")

    private val CITY_SYNONYMS = mapOf(
        "bangalore" to "bengaluru",
        "kolkatta" to "kolkata",
        "calcutta" to "kolkata",
        "bombay" to "mumbai",
        "madras" to "chennai",
        "trichy" to "tiruchirappalli",
        "cochin" to "kochi",
        "baroda" to "vadodara",
        "trivandrum" to "thiruvananthapuram",
        "mysore" to "mysuru",
        "mangalore" to "mangaluru",
        "poona" to "pune",
        "bharathi" to "bharati",
        "pondicherry" to "puducherry",
        "gauhati" to "guwahati",
        "allahabad" to "prayagraj",
        "cawnpore" to "kanpur",
        "panjim" to "panaji"
    )

    fun isAkashvaniStation(station: Station): Boolean {
        if (station.isDynamicAir) return true
        val cat = station.category.lowercase()
        val name = station.name.lowercase()
        return cat == "air" ||
            cat.contains("all india") ||
            name.contains("akashvani") ||
            name.contains("aakashvani") ||
            name.contains("vividh bharati") ||
            name.contains("vividh bharathi") ||
            name.contains("fm rainbow") ||
            name.contains("fm gold") ||
            name.startsWith("air ") ||
            name.contains("all india radio")
    }

    fun normalizeKey(value: String): String {
        val noIndicParens = NON_ASCII_PARENS.replace(value.lowercase().trim(), " ")
        val noBitrate = BITRATE_SUFFIX.replace(noIndicParens, " ")
        val alnum = NON_ALNUM.replace(noBitrate, " ")
        val collapsed = MULTI_SPACE.replace(alnum, " ").trim()
        if (collapsed.isBlank()) return ""
        return collapsed.split(" ").joinToString(" ") { token ->
            CITY_SYNONYMS[token] ?: token
        }
    }

    /**
     * Generates strict normalized comparison tokens for AIR / Akashvani matching while
     * strictly preserving city/regional and service specificity:
     * - "FM Gold Mumbai" will NEVER produce a key matching "FM Gold Delhi" or "FM Gold Chennai".
     * - "Vividh Bharati Jaipur" will NEVER produce bare "vividh bharati" (national).
     */
    fun buildAirMatchKeys(name: String, state: String = ""): Set<String> {
        val keys = linkedSetOf<String>()
        val norm = normalizeKey(name)
        if (norm.isBlank()) return keys
        keys.add(norm)

        // Strip common AIR/Akashvani prefixes so "AIR Raagam" matches "Raagam" and "Akashvani Pune" matches "AIR Pune"
        val stripped = norm
            .removePrefix("all india radio ")
            .removePrefix("akashvani ")
            .removePrefix("aakashvani ")
            .removePrefix("air ")
            .trim()

        if (stripped.length >= 3) {
            keys.add(stripped)
            keys.add("air $stripped")
            keys.add("akashvani $stripped")
        }

        // Canonical national service aliases ONLY when exact (never for regional city variants)
        when (stripped) {
            "vividh bharati", "vividh bharati fm", "vividh bharati national", "vividh bharati delhi" -> {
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
                keys.add("indraprastha")
                keys.add("air indraprastha")
            }
            "raagam", "akashvaniraagam" -> {
                keys.add("raagam")
                keys.add("air raagam")
            }
            "live news 24x7", "air news", "news on air", "all india radio live", "live" -> {
                keys.add("live news 24x7")
            }
        }

        // Swap word order for regional FM Rainbow / FM Gold / Vividh Bharati variants
        // e.g., "lucknow fm rainbow" <-> "fm rainbow lucknow" (always keeps the city token!)
        if (stripped.endsWith(" fm rainbow")) {
            val city = stripped.removeSuffix(" fm rainbow").trim()
            if (city.isNotBlank()) keys.add("fm rainbow $city")
        } else if (stripped.startsWith("fm rainbow ")) {
            val city = stripped.removePrefix("fm rainbow ").trim()
            if (city.isNotBlank()) keys.add("$city fm rainbow")
        }

        if (stripped.endsWith(" fm gold")) {
            val city = stripped.removeSuffix(" fm gold").trim()
            if (city.isNotBlank()) keys.add("fm gold $city")
        } else if (stripped.startsWith("fm gold ")) {
            val city = stripped.removePrefix("fm gold ").trim()
            if (city.isNotBlank()) keys.add("$city fm gold")
        }

        if (stripped.startsWith("vividh bharati ")) {
            val city = stripped.removePrefix("vividh bharati ").trim()
            if (city.isNotBlank() && city != "fm" && city != "national") {
                keys.add("$city vividh bharati")
                keys.add("vbs $city")
            }
        } else if (stripped.endsWith(" vividh bharati")) {
            val city = stripped.removeSuffix(" vividh bharati").trim()
            if (city.isNotBlank()) {
                keys.add("vividh bharati $city")
                keys.add("vbs $city")
            }
        } else if (stripped.startsWith("vbs ")) {
            val city = stripped.removePrefix("vbs ").trim()
            if (city.isNotBlank()) {
                keys.add("vividh bharati $city")
                keys.add("$city vividh bharati")
            }
        }

        // Handle "bhopal fm" <-> "bhopal" only as explicit city-qualified secondary key
        if (stripped.endsWith(" fm") && !stripped.contains("rainbow") && !stripped.contains("gold")) {
            val city = stripped.removeSuffix(" fm").trim()
            if (city.length >= 4 && !city.contains(" ")) {
                keys.add("akashvani $city")
                keys.add(city)
            }
        }

        val normState = normalizeKey(state)
        if (normState.isNotBlank() && normState != "national" && normState != "india" && stripped.isNotBlank()) {
            keys.add("$stripped $normState")
        }
        return keys
    }

    /**
     * Resolves the exact upstream AkashvaniEntry for a single station (used before playback).
     * Priority:
     * 1. Unique EPG ID match (exact)
     * 2. Stable key match (`akashvani:epg:<id>`)
     * 3. Exact stream URL match
     * 4. Strict region-preserving normalized AIR key match
     */
    fun findMatchingEntry(station: Station, entries: List<AkashvaniEntry>): AkashvaniEntry? {
        if (entries.isEmpty()) return null

        // 1. Unique EPG ID first
        if (station.epgId.isNotBlank()) {
            entries.firstOrNull { it.epgId.equals(station.epgId, ignoreCase = true) }?.let { return it }
        }

        // 2. Stable key
        if (station.stableKey.isNotBlank()) {
            entries.firstOrNull { it.stableKey == station.stableKey }?.let { return it }
        }

        // 3. Exact stream URL
        val stationUrl = station.url.trim()
        if (stationUrl.isNotBlank()) {
            entries.firstOrNull { it.streamUrl.equals(stationUrl, ignoreCase = true) }?.let { return it }
        }

        // 4. Strict region-preserving AIR key match
        val stationKeys = buildAirMatchKeys(station.name, station.location)
        if (stationKeys.isEmpty()) return null
        return entries.firstOrNull { entry ->
            val entryKeys = buildAirMatchKeys(entry.name, entry.state)
            entryKeys.any { it in stationKeys }
        }
    }

    /**
     * Generates a stable, deterministic positive Int ID in [100_000, 999_999]
     * from a station's stableKey (anchored on unique epg_id when available) so newly added
     * dynamic AIR stations keep identical IDs across restarts (preserving user favorites and history).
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
     * - Matches by unique EPG ID first wherever available.
     * - Uses the exact current stream_url returned by GitHub (outdated bundled URLs never override).
     * - Never merges two different regional AIR stations (distinct EPG IDs never collide).
     * - Preserves original station IDs, logos, favorites, listening history, and all non-AIR channels.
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

        // Indexes for O(1) lookup against existing/imported AIR stations
        val byEpgId = HashMap<String, Int>()
        val byStableKey = HashMap<String, Int>()
        val byExactUrl = HashMap<String, MutableList<Int>>()
        val byAirKey = HashMap<String, MutableList<Int>>()

        mutableList.forEachIndexed { idx, station ->
            if (station.epgId.isNotBlank()) byEpgId[station.epgId] = idx
            if (station.stableKey.isNotBlank()) byStableKey[station.stableKey] = idx
            if (isAkashvaniStation(station)) {
                val u = station.url.trim().lowercase()
                if (u.isNotBlank()) {
                    byExactUrl.getOrPut(u) { mutableListOf() }.add(idx)
                }
                buildAirMatchKeys(station.name, station.location).forEach { key ->
                    byAirKey.getOrPut(key) { mutableListOf() }.add(idx)
                }
            }
        }

        var updatedExisting = 0
        var addedNew = 0
        var repaired = 0
        // Maps claimed base index -> epgId/stableKey that claimed it, preventing two different
        // regional Akashvani stations from ever merging into the same existing slot!
        val claimedByKey = HashMap<Int, String>()

        for (entry in akashvaniEntries) {
            val claimToken = entry.epgId.ifBlank { entry.stableKey }

            // 1. Unique EPG ID match (highest priority)
            var matchIdx: Int? = if (entry.epgId.isNotBlank()) byEpgId[entry.epgId] else null

            // 2. Stable key match
            if (matchIdx == null) {
                val candidate = byStableKey[entry.stableKey]
                if (candidate != null && isCompatibleForEntry(mutableList[candidate], entry, claimedByKey[candidate], claimToken)) {
                    matchIdx = candidate
                }
            }

            // 3. Exact stream URL match (only if not owned by a different EPG ID)
            if (matchIdx == null) {
                val urlCandidates = byExactUrl[entry.streamUrl.trim().lowercase()]
                if (!urlCandidates.isNullOrEmpty()) {
                    matchIdx = urlCandidates.firstOrNull { idx ->
                        isCompatibleForEntry(mutableList[idx], entry, claimedByKey[idx], claimToken)
                    }
                }
            }

            // 4. Strict region-preserving normalized AIR key match (NEVER overwrites an already-claimed regional station!)
            if (matchIdx == null) {
                val entryKeys = buildAirMatchKeys(entry.name, entry.state)
                outer@ for (key in entryKeys) {
                    val candidates = byAirKey[key] ?: continue
                    for (idx in candidates) {
                        if (isCompatibleForEntry(mutableList[idx], entry, claimedByKey[idx], claimToken)) {
                            matchIdx = idx
                            break@outer
                        }
                    }
                }
            }

            if (matchIdx != null) {
                val existing = mutableList[matchIdx]
                claimedByKey[matchIdx] = claimToken

                val urlChanged = !existing.url.equals(entry.streamUrl, ignoreCase = true)
                val wasBrokenOrOutdated = existing.status == StreamStatus.TEMPORARILY_UNAVAILABLE ||
                    existing.status == StreamStatus.PLAYBACK_FAILED ||
                    existing.url.contains("bitgravity.com", ignoreCase = true)

                val newAlts = LinkedHashSet<String>()
                // Retain previous non-duplicate URLs only as secondary fallbacks behind the exact GitHub URL
                if (urlChanged && existing.url.isNotBlank() && !existing.url.contains("bitgravity.com", ignoreCase = true)) {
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
                    "Live URL synced from Akashvani GitHub (EPG #${entry.epgId.ifBlank { "N/A" }})"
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
                // Newly published or distinct regional Akashvani station — keep separate with deterministic ID
                val newId = deterministicAirId(entry.stableKey, usedIds)
                usedIds.add(newId)

                val displayName = if (entry.name.startsWith("AIR ", ignoreCase = true) ||
                    entry.name.startsWith("Akashvani", ignoreCase = true) ||
                    entry.name.contains("Vividh Bharati", ignoreCase = true) ||
                    entry.name.contains("FM Gold", ignoreCase = true) ||
                    entry.name.contains("FM Rainbow", ignoreCase = true) ||
                    entry.name.contains("Live News", ignoreCase = true) ||
                    entry.name.startsWith("VBS ", ignoreCase = true)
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

                val officialAirLogo = com.example.logo.AkashvaniLogoCatalog.officialNetworkLogoFor(displayName)
                val newStation = Station(
                    id = newId,
                    name = displayName,
                    slogan = sloganText,
                    location = formattedLoc,
                    url = entry.streamUrl,
                    logo = officialAirLogo,
                    color = if (isNews) "#FF1744" else "#FF7A00",
                    category = if (isNews) "News" else "All India Radio",
                    isPopular = entry.state.equals("NATIONAL", ignoreCase = true),
                    isTrending = false,
                    isFavorite = false,
                    image = officialAirLogo,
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
                    lastStatusNote = "Synced live from Akashvani GitHub (EPG #${entry.epgId.ifBlank { "N/A" }})"
                )
                mutableList.add(newStation)
                val newIdx = mutableList.lastIndex
                claimedByKey[newIdx] = claimToken
                byStableKey[entry.stableKey] = newIdx
                if (entry.epgId.isNotBlank()) byEpgId[entry.epgId] = newIdx
                addedNew++
            }
        }

        // Also refresh any remaining bundled duplicate alias slots (e.g., "FM Gold" id=49 and "Delhi FM Rainbow" id=38)
        // ONLY when they have no conflicting EPG ID and strictly match a live upstream entry's keys,
        // without overriding any already-claimed distinct EPG station.
        for (idx in mutableList.indices) {
            if (idx in claimedByKey) continue
            val st = mutableList[idx]
            if (!isAkashvaniStation(st)) continue
            if (st.url.contains("bitgravity.com", ignoreCase = true)) {
                val resolved = findMatchingEntry(st, akashvaniEntries)
                if (resolved != null && !resolved.streamUrl.equals(st.url, ignoreCase = true)) {
                    mutableList[idx] = st.copy(
                        url = resolved.streamUrl,
                        epgId = resolved.epgId.ifBlank { st.epgId },
                        epgUrl = resolved.epgUrl.ifBlank { st.epgUrl },
                        isDynamicAir = true,
                        formatHint = if (resolved.streamUrl.contains(".m3u8", ignoreCase = true)) "HLS" else st.formatHint,
                        status = StreamStatus.UNVERIFIED,
                        lastStatusNote = "Updated outdated AIR URL via Akashvani (EPG #${resolved.epgId})"
                    )
                    repaired++
                }
            }
        }

        return AkashvaniMergeOutcome(
            stations = mutableList,
            updatedExistingCount = updatedExisting,
            addedNewAirCount = addedNew,
            repairedCount = repaired
        )
    }

    private fun isCompatibleForEntry(
        existing: Station,
        entry: AkashvaniEntry,
        alreadyClaimedBy: String?,
        claimToken: String
    ): Boolean {
        // Never allow a different Akashvani entry to overwrite an already-claimed station
        if (alreadyClaimedBy != null && alreadyClaimedBy != claimToken) return false
        // If existing already has a distinct EPG ID, never merge a different EPG ID into it
        if (existing.epgId.isNotBlank() && entry.epgId.isNotBlank() &&
            !existing.epgId.equals(entry.epgId, ignoreCase = true)
        ) {
            return false
        }
        return true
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
