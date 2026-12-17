package com.example.recommendation

import android.content.Context
import android.content.SharedPreferences
import com.example.data.Station
import com.example.data.StreamStatus
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ln
import kotlin.math.min

/**
 * Per-station listening activity record — populated ONLY from genuine confirmed playback sessions.
 */
data class StationListeningRecord(
    val stationId: Int,
    val playCount: Int = 0,
    val totalListeningSeconds: Long = 0L,
    val lastPlayedAtMs: Long = 0L,
    val category: String = "",
    val language: String = "",
    val location: String = ""
)

data class UserListeningProfile(
    val profileKey: String = "local_default",
    val stationRecords: Map<Int, StationListeningRecord> = emptyMap(),
    val updatedAtMs: Long = 0L
) {
    val hasListeningHistory: Boolean
        get() = stationRecords.values.any { it.playCount > 0 || it.totalListeningSeconds >= MIN_MEANINGFUL_SECONDS }

    companion object {
        const val MIN_MEANINGFUL_SECONDS = 10L
    }
}

/**
 * Persists per-user listening history locally in SharedPreferences (JSON).
 * Zero external tracking, zero paid AI APIs, separate storage per user profile.
 */
class ListeningHistoryStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadProfile(profileKey: String): UserListeningProfile {
        val safeKey = sanitizeKey(profileKey)
        val raw = prefs.getString("profile_$safeKey", null) ?: return UserListeningProfile(profileKey = safeKey)
        return runCatching {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("records") ?: JSONArray()
            val map = LinkedHashMap<Int, StationListeningRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optInt("id", -1)
                if (id <= 0) continue
                map[id] = StationListeningRecord(
                    stationId = id,
                    playCount = obj.optInt("plays", 0).coerceAtLeast(0),
                    totalListeningSeconds = obj.optLong("sec", 0L).coerceAtLeast(0L),
                    lastPlayedAtMs = obj.optLong("lastAt", 0L).coerceAtLeast(0L),
                    category = obj.optString("cat", ""),
                    language = obj.optString("lang", ""),
                    location = obj.optString("loc", "")
                )
            }
            UserListeningProfile(
                profileKey = safeKey,
                stationRecords = map,
                updatedAtMs = root.optLong("updatedAt", 0L)
            )
        }.getOrElse {
            UserListeningProfile(profileKey = safeKey)
        }
    }

    fun saveProfile(profile: UserListeningProfile) {
        val safeKey = sanitizeKey(profile.profileKey)
        val arr = JSONArray()
        // Keep top 200 most relevant records bounded so storage stays lightweight
        profile.stationRecords.values
            .sortedByDescending { it.lastPlayedAtMs }
            .take(200)
            .forEach { rec ->
                arr.put(
                    JSONObject().apply {
                        put("id", rec.stationId)
                        put("plays", rec.playCount)
                        put("sec", rec.totalListeningSeconds)
                        put("lastAt", rec.lastPlayedAtMs)
                        put("cat", rec.category)
                        put("lang", rec.language)
                        put("loc", rec.location)
                    }
                )
            }
        val root = JSONObject().apply {
            put("updatedAt", profile.updatedAtMs)
            put("records", arr)
        }
        prefs.edit().putString("profile_$safeKey", root.toString()).apply()
    }

    /**
     * Records confirmed playback activity (only called after real playback threshold is met).
     */
    fun recordSuccessfulPlayback(
        profileKey: String,
        station: Station,
        additionalSeconds: Long,
        incrementSessionCount: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): UserListeningProfile {
        if (additionalSeconds <= 0L && !incrementSessionCount) {
            return loadProfile(profileKey)
        }
        val current = loadProfile(profileKey)
        val existing = current.stationRecords[station.id]
        val updatedRecord = StationListeningRecord(
            stationId = station.id,
            playCount = (existing?.playCount ?: 0) + if (incrementSessionCount) 1 else 0,
            totalListeningSeconds = (existing?.totalListeningSeconds ?: 0L) + additionalSeconds.coerceAtLeast(0L),
            lastPlayedAtMs = nowMs,
            category = station.category.ifBlank { existing?.category.orEmpty() },
            language = station.language.ifBlank { existing?.language.orEmpty() },
            location = station.location.ifBlank { existing?.location.orEmpty() }
        )
        val nextMap = current.stationRecords.toMutableMap()
        nextMap[station.id] = updatedRecord
        val nextProfile = current.copy(
            stationRecords = nextMap,
            updatedAtMs = nowMs
        )
        saveProfile(nextProfile)
        return nextProfile
    }

    fun clearProfile(profileKey: String): UserListeningProfile {
        val safeKey = sanitizeKey(profileKey)
        prefs.edit().remove("profile_$safeKey").apply()
        return UserListeningProfile(profileKey = safeKey, stationRecords = emptyMap(), updatedAtMs = System.currentTimeMillis())
    }

    private fun sanitizeKey(raw: String): String {
        val clean = raw.trim().replace(Regex("[^A-Za-z0-9_-]"), "_")
        return if (clean.isBlank()) "local_default" else clean.take(64)
    }

    companion object {
        private const val PREFS_NAME = "wave_listening_intelligence"
    }
}

/**
 * Lightweight, local, cost-free Weighted Recommendation Engine for "Suggested for you".
 *
 * Initial scoring weights (normalized & redistributed automatically when signals are absent):
 * - Preferred genres / categories: 30%
 * - Preferred languages: 25%
 * - Listening history & frequency: 20%
 * - Similarity to favorite stations: 15%
 * - Recency & station discovery: 10%
 */
object LocalRecommendationEngine {

    const val WEIGHT_GENRE = 0.30
    const val WEIGHT_LANGUAGE = 0.25
    const val WEIGHT_HISTORY = 0.20
    const val WEIGHT_FAVORITES = 0.15
    const val WEIGHT_RECENCY_DISCOVERY = 0.10

    data class NormalizedWeights(
        val genre: Double,
        val language: Double,
        val history: Double,
        val favorites: Double,
        val recencyDiscovery: Double
    )

    /**
     * Dynamically normalizes and redistributes weights across available signals so total always sums to 1.0.
     */
    fun computeNormalizedWeights(
        hasGenreSignal: Boolean,
        hasLanguageSignal: Boolean,
        hasHistorySignal: Boolean,
        hasFavoriteSignal: Boolean,
        hasDiscoverySignal: Boolean
    ): NormalizedWeights {
        val rawGenre = if (hasGenreSignal) WEIGHT_GENRE else 0.0
        val rawLang = if (hasLanguageSignal) WEIGHT_LANGUAGE else 0.0
        val rawHist = if (hasHistorySignal) WEIGHT_HISTORY else 0.0
        val rawFav = if (hasFavoriteSignal) WEIGHT_FAVORITES else 0.0
        val rawDisc = if (hasDiscoverySignal) WEIGHT_RECENCY_DISCOVERY else 0.0

        val total = rawGenre + rawLang + rawHist + rawFav + rawDisc
        if (total <= 0.0) {
            return NormalizedWeights(0.0, 0.0, 0.0, 0.0, 0.0)
        }
        return NormalizedWeights(
            genre = rawGenre / total,
            language = rawLang / total,
            history = rawHist / total,
            favorites = rawFav / total,
            recencyDiscovery = rawDisc / total
        )
    }

    /**
     * Produces deduplicated, healthy, personalized (or cold-start) station recommendations.
     */
    fun generateRecommendations(
        allStations: List<Station>,
        favoriteStations: List<Station>,
        profile: UserListeningProfile,
        currentStationId: Int?,
        preferredAppLanguage: String = "",
        limit: Int = 10,
        nowMs: Long = System.currentTimeMillis()
    ): List<Station> {
        if (allStations.isEmpty() || limit <= 0) return emptyList()

        // Exclude known unavailable stations & the currently playing station, and deduplicate cleanly
        val seenNames = HashSet<String>()
        val candidates = allStations.filter { st ->
            if (st.id == currentStationId) return@filter false
            if (isKnownUnavailable(st)) return@filter false
            val normName = st.name.trim().lowercase()
            if (normName.isBlank()) return@filter false
            seenNames.add(normName)
        }
        if (candidates.isEmpty()) return emptyList()

        val hasHistory = profile.hasListeningHistory
        val hasFavorites = favoriteStations.isNotEmpty()

        // Cold-start experience when user has neither listening history nor favorites
        if (!hasHistory && !hasFavorites) {
            return buildColdStartSelection(
                candidates = candidates,
                preferredAppLanguage = preferredAppLanguage,
                limit = limit
            )
        }

        val stationById = allStations.associateBy { it.id }

        // 1. Build weighted Genre / Category affinity map from listening duration, frequency & favorites
        val genreScores = HashMap<String, Double>()
        val languageScores = HashMap<String, Double>()
        val regionScores = HashMap<String, Double>()

        profile.stationRecords.values.forEach { rec ->
            val st = stationById[rec.stationId]
            val engagement = computeEngagementScore(rec.playCount, rec.totalListeningSeconds)
            if (engagement <= 0.0) return@forEach

            val cat = (st?.category ?: rec.category).trim().lowercase()
            val lang = (st?.language ?: rec.language).trim().lowercase()
            val loc = (st?.location ?: rec.location).trim().lowercase()

            if (cat.isNotBlank()) genreScores[cat] = (genreScores[cat] ?: 0.0) + engagement
            if (lang.isNotBlank()) languageScores[lang] = (languageScores[lang] ?: 0.0) + engagement
            if (loc.isNotBlank() && loc != "india") {
                regionScores[loc] = (regionScores[loc] ?: 0.0) + engagement
            }

            // Extract meaningful genre tokens (e.g., bollywood, retro, devotional, news, punjabi, classical)
            extractGenreTokens(st?.name.orEmpty(), cat, st?.slogan.orEmpty()).forEach { tok ->
                genreScores[tok] = (genreScores[tok] ?: 0.0) + engagement * 0.65
            }
        }

        // Blend favorites into genre, language & region affinities
        val favCategories = HashSet<String>()
        val favLanguages = HashSet<String>()
        val favLocations = HashSet<String>()
        val favTokens = HashSet<String>()

        favoriteStations.forEach { fav ->
            val cat = fav.category.trim().lowercase()
            val lang = fav.language.trim().lowercase()
            val loc = fav.location.trim().lowercase()
            if (cat.isNotBlank()) {
                favCategories.add(cat)
                genreScores[cat] = (genreScores[cat] ?: 0.0) + 1.8
            }
            if (lang.isNotBlank()) {
                favLanguages.add(lang)
                languageScores[lang] = (languageScores[lang] ?: 0.0) + 1.8
            }
            if (loc.isNotBlank() && loc != "india") {
                favLocations.add(loc)
                regionScores[loc] = (regionScores[loc] ?: 0.0) + 1.2
            }
            extractGenreTokens(fav.name, cat, fav.slogan).forEach { tok ->
                favTokens.add(tok)
                genreScores[tok] = (genreScores[tok] ?: 0.0) + 0.9
            }
        }

        val maxGenre = genreScores.values.maxOrNull()?.coerceAtLeast(0.001) ?: 0.0
        val maxLang = languageScores.values.maxOrNull()?.coerceAtLeast(0.001) ?: 0.0
        val maxRegion = regionScores.values.maxOrNull()?.coerceAtLeast(0.001) ?: 0.0
        val maxHistoryEngagement = profile.stationRecords.values
            .maxOfOrNull { computeEngagementScore(it.playCount, it.totalListeningSeconds) }
            ?.coerceAtLeast(0.001) ?: 0.0

        val weights = computeNormalizedWeights(
            hasGenreSignal = genreScores.isNotEmpty(),
            hasLanguageSignal = languageScores.isNotEmpty(),
            hasHistorySignal = hasHistory,
            hasFavoriteSignal = hasFavorites,
            hasDiscoverySignal = true
        )

        val scored = candidates.map { station ->
            val cat = station.category.trim().lowercase()
            val lang = station.language.trim().lowercase()
            val loc = station.location.trim().lowercase()
            val tokens = extractGenreTokens(station.name, cat, station.slogan)

            // Signal 1: Preferred genres / categories (0..1)
            val genreSignal = if (maxGenre > 0.0) {
                val directCat = genreScores[cat] ?: 0.0
                val tokenBoost = tokens.maxOfOrNull { genreScores[it] ?: 0.0 } ?: 0.0
                min(1.0, (directCat + tokenBoost * 0.5) / maxGenre)
            } else 0.0

            // Signal 2: Preferred languages (0..1)
            val langSignal = if (maxLang > 0.0 && lang.isNotBlank()) {
                min(1.0, (languageScores[lang] ?: 0.0) / maxLang)
            } else if (maxLang > 0.0) {
                // Infer language token from station name/category if language field is empty
                val inferred = tokens.maxOfOrNull { languageScores[it] ?: 0.0 } ?: 0.0
                min(0.85, inferred / maxLang)
            } else 0.0

            // Signal 3: Listening history & frequency (0..1)
            val rec = profile.stationRecords[station.id]
            val historySignal = if (rec != null && maxHistoryEngagement > 0.0) {
                min(1.0, computeEngagementScore(rec.playCount, rec.totalListeningSeconds) / maxHistoryEngagement)
            } else 0.0

            // Signal 4: Similarity to favorite stations (0..1)
            val favSimilarity = if (hasFavorites) {
                var sim = 0.0
                if (cat.isNotBlank() && cat in favCategories) sim += 0.45
                if (lang.isNotBlank() && lang in favLanguages) sim += 0.35
                if (loc.isNotBlank() && loc in favLocations) sim += 0.10
                if (tokens.any { it in favTokens }) sim += 0.20
                min(1.0, sim)
            } else 0.0

            // Signal 5: Recency, regional affinity & discovery (0..1)
            val regionMatch = if (maxRegion > 0.0 && loc.isNotBlank()) {
                min(1.0, (regionScores[loc] ?: 0.0) / maxRegion)
            } else 0.0
            val isUndiscovered = rec == null
            val discoveryFactor = when {
                isUndiscovered && (genreSignal >= 0.35 || langSignal >= 0.35 || favSimilarity >= 0.35) -> 0.85
                rec != null && nowMs > 0L -> {
                    val ageHours = ((nowMs - rec.lastPlayedAtMs).coerceAtLeast(0L)) / (1000.0 * 60.0 * 60.0)
                    // Favor moderately recent favorites without spamming what was just played minutes ago
                    when {
                        ageHours < 1.0 -> 0.25
                        ageHours < 72.0 -> 0.70
                        else -> 0.45
                    }
                }
                else -> 0.30
            }
            val recencyDiscoverySignal = min(1.0, discoveryFactor * 0.75 + regionMatch * 0.25)

            // Small tie-breaker for verified working health & featured reliability (never dominates user taste)
            val healthTieBreaker = when {
                station.status == StreamStatus.VERIFIED_WORKING -> 0.05
                station.isPopular -> 0.02
                else -> 0.0
            }

            val totalScore = (genreSignal * weights.genre) +
                (langSignal * weights.language) +
                (historySignal * weights.history) +
                (favSimilarity * weights.favorites) +
                (recencyDiscoverySignal * weights.recencyDiscovery) +
                healthTieBreaker

            ScoredStation(station = station, score = totalScore, isUndiscovered = isUndiscovered)
        }.sortedWith(
            compareByDescending<ScoredStation> { it.score }
                .thenByDescending { it.station.status == StreamStatus.VERIFIED_WORKING }
                .thenBy { it.station.id }
        )

        // Blend top personalized matches while guaranteeing at least 2 relevant undiscovered stations when available
        val result = ArrayList<Station>(limit)
        val pickedIds = HashSet<Int>()
        val topPool = scored.take(limit * 3)

        val undiscoveredPool = topPool.filter { it.isUndiscovered && it.score > 0.15 }
        val reservedDiscoveryCount = min(2, undiscoveredPool.size)
        val mainSlots = (limit - reservedDiscoveryCount).coerceAtLeast(1)

        for (item in topPool) {
            if (result.size >= mainSlots) break
            if (pickedIds.add(item.station.id)) {
                result.add(item.station)
            }
        }
        for (item in undiscoveredPool) {
            if (result.size >= limit) break
            if (pickedIds.add(item.station.id)) {
                result.add(item.station)
            }
        }
        for (item in scored) {
            if (result.size >= limit) break
            if (pickedIds.add(item.station.id)) {
                result.add(item.station)
            }
        }

        return result
    }

    /**
     * Generates contextual "Suggested for you" recommendations for the Full-Screen Now Playing screen.
     *
     * Combines:
     * 1. Strong current-station similarity (genre, language, regional/brand/token affinity) so playing
     *    e.g. Mirchi Top 20 suggests Hindi/Bollywood stations, Punjabi Radio suggests Punjabi stations,
     *    BBC Radio suggests English stations, and Devotional stations suggest Devotional stations.
     * 2. Existing local user listening preferences (history, frequency, favorites, regional taste).
     *
     * Always excludes the currently playing station (by ID and normalized name), excludes known
     * unavailable streams, deduplicates by normalized name, and works cleanly for new users via
     * category/language-anchored recommendations.
     */
    fun generateNowPlayingRecommendations(
        allStations: List<Station>,
        currentStation: Station?,
        favoriteStations: List<Station>,
        profile: UserListeningProfile,
        preferredAppLanguage: String = "",
        limit: Int = 12,
        nowMs: Long = System.currentTimeMillis()
    ): List<Station> {
        if (allStations.isEmpty() || limit <= 0) return emptyList()
        if (currentStation == null) {
            return generateRecommendations(
                allStations = allStations,
                favoriteStations = favoriteStations,
                profile = profile,
                currentStationId = null,
                preferredAppLanguage = preferredAppLanguage,
                limit = limit,
                nowMs = nowMs
            )
        }

        val currentNormName = currentStation.name.trim().lowercase()
        val seenNames = HashSet<String>()
        if (currentNormName.isNotBlank()) seenNames.add(currentNormName)

        val candidates = allStations.filter { st ->
            if (st.id == currentStation.id) return@filter false
            if (isKnownUnavailable(st)) return@filter false
            val normName = st.name.trim().lowercase()
            if (normName.isBlank()) return@filter false
            seenNames.add(normName)
        }
        if (candidates.isEmpty()) return emptyList()

        // Current station contextual signals
        val curCat = currentStation.category.trim().lowercase()
        val curLang = currentStation.language.trim().lowercase()
        val curLoc = currentStation.location.trim().lowercase()
        val curTokens = extractGenreTokens(currentStation.name, curCat, currentStation.slogan, curLang)
        val curInferredLangs = curTokens.intersect(LANGUAGE_TOKENS)

        // Reuse existing user listening + favorites preference signals
        val hasHistory = profile.hasListeningHistory
        val hasFavorites = favoriteStations.isNotEmpty()
        val hasUserPrefs = hasHistory || hasFavorites

        val stationById = allStations.associateBy { it.id }
        val genreScores = HashMap<String, Double>()
        val languageScores = HashMap<String, Double>()
        val regionScores = HashMap<String, Double>()
        val favCategories = HashSet<String>()
        val favLanguages = HashSet<String>()
        val favTokens = HashSet<String>()

        if (hasHistory) {
            profile.stationRecords.values.forEach { rec ->
                val st = stationById[rec.stationId]
                val engagement = computeEngagementScore(rec.playCount, rec.totalListeningSeconds)
                if (engagement <= 0.0) return@forEach

                val cat = (st?.category ?: rec.category).trim().lowercase()
                val lang = (st?.language ?: rec.language).trim().lowercase()
                val loc = (st?.location ?: rec.location).trim().lowercase()
                if (cat.isNotBlank()) genreScores[cat] = (genreScores[cat] ?: 0.0) + engagement
                if (lang.isNotBlank()) languageScores[lang] = (languageScores[lang] ?: 0.0) + engagement
                if (loc.isNotBlank() && !isGenericLocation(loc)) {
                    regionScores[loc] = (regionScores[loc] ?: 0.0) + engagement
                }
                extractGenreTokens(st?.name.orEmpty(), cat, st?.slogan.orEmpty(), lang).forEach { tok ->
                    genreScores[tok] = (genreScores[tok] ?: 0.0) + engagement * 0.65
                }
            }
        }

        if (hasFavorites) {
            favoriteStations.forEach { fav ->
                val cat = fav.category.trim().lowercase()
                val lang = fav.language.trim().lowercase()
                val loc = fav.location.trim().lowercase()
                if (cat.isNotBlank()) {
                    favCategories.add(cat)
                    genreScores[cat] = (genreScores[cat] ?: 0.0) + 1.6
                }
                if (lang.isNotBlank()) {
                    favLanguages.add(lang)
                    languageScores[lang] = (languageScores[lang] ?: 0.0) + 1.6
                }
                if (loc.isNotBlank() && !isGenericLocation(loc)) {
                    regionScores[loc] = (regionScores[loc] ?: 0.0) + 1.1
                }
                extractGenreTokens(fav.name, cat, fav.slogan, lang).forEach { tok ->
                    favTokens.add(tok)
                    genreScores[tok] = (genreScores[tok] ?: 0.0) + 0.8
                }
            }
        }

        val maxGenre = genreScores.values.maxOrNull()?.coerceAtLeast(0.001) ?: 0.0
        val maxLang = languageScores.values.maxOrNull()?.coerceAtLeast(0.001) ?: 0.0
        val maxRegion = regionScores.values.maxOrNull()?.coerceAtLeast(0.001) ?: 0.0
        val maxHistoryEngagement = profile.stationRecords.values
            .maxOfOrNull { computeEngagementScore(it.playCount, it.totalListeningSeconds) }
            ?.coerceAtLeast(0.001) ?: 0.0

        // Blend ratio: strongly anchored to the currently playing station while personalized by user history/favorites
        val contextWeight = if (hasUserPrefs) 0.62 else 0.90
        val personalWeight = if (hasUserPrefs) 0.34 else 0.06

        val scored = candidates.map { station ->
            val cat = station.category.trim().lowercase()
            val lang = station.language.trim().lowercase()
            val loc = station.location.trim().lowercase()
            val tokens = extractGenreTokens(station.name, cat, station.slogan, lang)
            val inferredLangs = tokens.intersect(LANGUAGE_TOKENS)

            // 1. Current-station contextual similarity (0..1)
            var contextSim = 0.0
            if (curCat.isNotBlank() && cat == curCat) {
                contextSim += 0.42
            } else if (curCat.isNotBlank() && cat.isNotBlank() && (cat.contains(curCat) || curCat.contains(cat))) {
                contextSim += 0.28
            }

            if (curLang.isNotBlank() && lang == curLang) {
                contextSim += 0.34
            } else if (curInferredLangs.isNotEmpty() && inferredLangs.any { it in curInferredLangs }) {
                contextSim += 0.28
            }

            if (curTokens.isNotEmpty() && tokens.isNotEmpty()) {
                val overlap = tokens.intersect(curTokens)
                if (overlap.isNotEmpty()) {
                    val unionSize = (tokens.size + curTokens.size - overlap.size).coerceAtLeast(1)
                    val jaccard = overlap.size.toDouble() / unionSize.toDouble()
                    contextSim += min(0.26, 0.12 + jaccard * 0.22)
                }
            }

            if (curLoc.isNotBlank() && !isGenericLocation(curLoc) && loc == curLoc) {
                contextSim += 0.12
            }
            if (currentStation.isDynamicAir && station.isDynamicAir) {
                contextSim += 0.08
            }
            val normalizedContext = min(1.0, contextSim)

            // 2. Personal preference affinity (0..1)
            val rec = profile.stationRecords[station.id]
            val personalScore = if (hasUserPrefs) {
                val gScore = if (maxGenre > 0.0) {
                    val directCat = genreScores[cat] ?: 0.0
                    val tokBoost = tokens.maxOfOrNull { genreScores[it] ?: 0.0 } ?: 0.0
                    min(1.0, (directCat + tokBoost * 0.5) / maxGenre)
                } else 0.0

                val lScore = if (maxLang > 0.0 && lang.isNotBlank()) {
                    min(1.0, (languageScores[lang] ?: 0.0) / maxLang)
                } else if (maxLang > 0.0) {
                    val inf = tokens.maxOfOrNull { languageScores[it] ?: 0.0 } ?: 0.0
                    min(0.85, inf / maxLang)
                } else 0.0

                val hScore = if (rec != null && maxHistoryEngagement > 0.0) {
                    min(1.0, computeEngagementScore(rec.playCount, rec.totalListeningSeconds) / maxHistoryEngagement)
                } else 0.0

                var fScore = 0.0
                if (hasFavorites) {
                    if (cat.isNotBlank() && cat in favCategories) fScore += 0.45
                    if (lang.isNotBlank() && lang in favLanguages) fScore += 0.35
                    if (tokens.any { it in favTokens }) fScore += 0.20
                    fScore = min(1.0, fScore)
                }

                val rScore = if (maxRegion > 0.0 && loc.isNotBlank()) {
                    min(1.0, (regionScores[loc] ?: 0.0) / maxRegion)
                } else 0.0

                (gScore * 0.32) + (lScore * 0.26) + (hScore * 0.20) + (fScore * 0.14) + (rScore * 0.08)
            } else {
                val prefLang = preferredAppLanguage.trim().lowercase()
                if (prefLang.isNotBlank() && (lang == prefLang || prefLang in inferredLangs)) 0.6 else 0.0
            }

            // 3. Health & popularity reliability tie-breaker
            val healthBonus = when {
                station.status == StreamStatus.VERIFIED_WORKING -> 0.04
                station.isPopular || station.isTrending -> 0.02
                else -> 0.0
            }

            // Slight recency penalty if this exact candidate was played in the last 30 minutes (keeps queue fresh)
            val freshPenalty = if (rec != null && nowMs > 0L && (nowMs - rec.lastPlayedAtMs) in 0L..(30L * 60_000L)) {
                0.04
            } else 0.0

            val total = (normalizedContext * contextWeight) +
                (personalScore * personalWeight) +
                healthBonus -
                freshPenalty

            ScoredStation(station = station, score = total, isUndiscovered = rec == null)
        }.sortedWith(
            compareByDescending<ScoredStation> { it.score }
                .thenByDescending { it.station.status == StreamStatus.VERIFIED_WORKING }
                .thenByDescending { it.station.isPopular || it.station.isTrending }
                .thenBy { it.station.id }
        )

        return scored.take(limit).map { it.station }
    }

    private fun buildColdStartSelection(
        candidates: List<Station>,
        preferredAppLanguage: String,
        limit: Int
    ): List<Station> {
        val prefLang = preferredAppLanguage.trim().lowercase()
        val ranked = candidates.sortedWith(
            compareByDescending<Station> { it.status == StreamStatus.VERIFIED_WORKING }
                .thenByDescending { it.isPopular || it.isTrending }
                .thenByDescending {
                    prefLang.isNotBlank() && (
                        it.language.equals(prefLang, ignoreCase = true) ||
                            it.category.contains(prefLang, ignoreCase = true)
                        )
                }
                .thenBy { it.id }
        )

        // Ensure balanced diversity across categories in cold-start (max 2 per category on first pass)
        val picked = ArrayList<Station>(limit)
        val pickedIds = HashSet<Int>()
        val catCounts = HashMap<String, Int>()

        for (st in ranked) {
            if (picked.size >= limit) break
            val catKey = st.category.trim().lowercase().ifBlank { "other" }
            val count = catCounts[catKey] ?: 0
            if (count < 2 && pickedIds.add(st.id)) {
                picked.add(st)
                catCounts[catKey] = count + 1
            }
        }
        for (st in ranked) {
            if (picked.size >= limit) break
            if (pickedIds.add(st.id)) {
                picked.add(st)
            }
        }
        return picked
    }

    private fun computeEngagementScore(playCount: Int, totalSeconds: Long): Double {
        if (playCount <= 0 && totalSeconds < UserListeningProfile.MIN_MEANINGFUL_SECONDS) return 0.0
        val durationPart = ln(1.0 + (totalSeconds.coerceAtLeast(0L) / 30.0))
        val freqPart = ln(1.0 + playCount.coerceAtLeast(0).toDouble()) * 1.25
        return durationPart + freqPart
    }

    private fun isKnownUnavailable(station: Station): Boolean {
        return station.status == StreamStatus.TEMPORARILY_UNAVAILABLE ||
            station.status == StreamStatus.PLAYBACK_FAILED ||
            station.status == StreamStatus.UNSUPPORTED
    }

    private fun isGenericLocation(loc: String): Boolean {
        return loc == "india" || loc == "global" || loc == "international" || loc == "worldwide" || loc == "web"
    }

    private val LANGUAGE_TOKENS = setOf(
        "hindi", "punjabi", "english", "tamil", "telugu", "malayalam",
        "marathi", "bengali", "bangla", "gujarati", "kannada", "bhojpuri", "urdu"
    )

    private fun extractGenreTokens(
        name: String,
        category: String,
        slogan: String,
        language: String = ""
    ): Set<String> {
        val combined = "$name $category $slogan $language".lowercase()
        val known = listOf(
            "hindi", "bollywood", "punjabi", "english", "tamil", "telugu", "malayalam",
            "marathi", "bengali", "bangla", "gujarati", "kannada", "bhojpuri", "urdu", "retro",
            "classic", "classical", "devotional", "bhakti", "gurbani", "sufi", "ghazal",
            "news", "akashvani", "air", "vividh", "indie", "pop", "rock", "chill", "lofi", "jazz",
            "international"
        )
        val tokens = known.filterTo(HashSet()) { combined.contains(it) }

        // Semantic inference for iconic station naming patterns
        if (combined.contains("mirchi") || combined.contains("filmi") || combined.contains("ishq")) {
            tokens.add("hindi")
            tokens.add("bollywood")
        }
        if (combined.contains("bbc") || combined.contains("capital fm") || combined.contains("npr") || combined.contains("lbc")) {
            tokens.add("english")
        }
        if (combined.contains("kirtan") || combined.contains("shabad") || combined.contains("aarti") ||
            combined.contains("mantra") || combined.contains("bhajan") || combined.contains("gurbani")
        ) {
            tokens.add("devotional")
        }
        if (combined.contains("dhol") || combined.contains("haanji") || combined.contains("bhangra")) {
            tokens.add("punjabi")
        }
        return tokens
    }

    private data class ScoredStation(
        val station: Station,
        val score: Double,
        val isUndiscovered: Boolean
    )
}
