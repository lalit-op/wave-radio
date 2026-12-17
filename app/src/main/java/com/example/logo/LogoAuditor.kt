package com.example.logo

import com.example.data.Station
import com.example.data.StationMerger
import java.net.URI

/**
 * Deterministic logo auditor & multi-factor station identity matcher.
 *
 * Responsibilities:
 * 1. Inspect every station to detect missing, dead/broken, placeholder, or mismatched logos
 *    (e.g., radiomirchi.webp applied to 270+ unrelated/AIR stations, generic wix/zeno favicons,
 *     Google Drive HTML links, and retired 404 Prasar Bharati 2020 URLs).
 * 2. Score candidate logos strictly by station name, frequency, language, country, and city/region
 *    so random logos are never assigned from weak name similarity alone.
 */
object LogoAuditor {

    private val FREQ_REGEX = Regex("\\b(8[7-9]|9\\d|10[0-8])\\.\\d\\b")
    private val NON_ALNUM = Regex("[^a-z0-9\\s]")
    private val MULTI_SPACE = Regex("\\s+")

    // Known dead or generic placeholder URL substrings observed during real audit of stations.json
    private val KNOWN_DEAD_URLS = setOf(
        "prasarbharati.gov.in/wp-content/uploads/2020/04/cropped-pblogo-180x180.png"
    )

    private val GENERIC_PLACEHOLDER_PATTERNS = listOf(
        "wix.com/favicon.ico",
        "zeno.fm/favicon.ico",
        "zeno.fm/static/icons/apple-icon",
        "ui-avatars.com/api",
        "gravatar.com/avatar",
        "drive.google.com/file",
        "drive.google.com/open",
        "drive.google.com/uc",
        "default-logo",
        "default_logo",
        "placeholder",
        "no-image",
        "no_image",
        "no-logo",
        "no_logo",
        "favicon.ico"
    )

    // Words too generic to prove brand identity by themselves
    private val STOP_WORDS = setOf(
        "radio", "fm", "am", "online", "live", "hd", "stream", "music", "hits", "songs",
        "india", "indian", "station", "channel", "the", "and", "of", "in", "by", "air", "all"
    )

    // Major Indian & international cities/regions for regional identity verification
    private val REGION_TOKENS = setOf(
        "delhi", "mumbai", "kolkata", "chennai", "bengaluru", "bangalore", "hyderabad",
        "pune", "ahmedabad", "jaipur", "lucknow", "patna", "bhopal", "chandigarh",
        "kochi", "cochin", "thiruvananthapuram", "trivandrum", "guwahati", "bhubaneswar",
        "cuttack", "nagpur", "indore", "surat", "vadodara", "rajkot", "coimbatore",
        "madurai", "tiruchirappalli", "trichy", "visakhapatnam", "vijayawada", "mysuru",
        "mysore", "mangaluru", "mangalore", "panaji", "panjim", "goa", "shimla", "srinagar",
        "jammu", "imphal", "shillong", "aizawl", "agartala", "kohima", "itanagar", "gangtok",
        "ranchi", "raipur", "dehradun", "puducherry", "pondicherry", "port", "blair",
        "varanasi", "kanpur", "agra", "prayagraj", "allahabad", "amritsar", "jalandhar",
        "ludhiana", "jodhpur", "udaipur", "kota", "dubai", "london", "toronto", "calgary",
        "vancouver", "sydney", "melbourne", "singapore", "fiji", "doha", "abu", "dhabi"
    )

    /**
     * Audits the complete station list in one pass, detecting cross-station placeholder reuse
     * as well as per-station missing/dead/mismatched logos.
     */
    fun auditAllStations(stations: List<Station>): Map<Int, LogoAuditResult> {
        // Detect URLs reused across > 5 stations with unrelated names (generic placeholder indicator)
        val urlToDistinctBrandCount = HashMap<String, MutableSet<String>>()
        for (st in stations) {
            val u = st.logo.trim().lowercase()
            if (u.isBlank()) continue
            val brand = primaryBrandToken(st.name)
            urlToDistinctBrandCount.getOrPut(u) { mutableSetOf() }.add(brand)
        }
        val reusedPlaceholderUrls = urlToDistinctBrandCount
            .filter { (url, brands) ->
                brands.size >= 6 &&
                    !url.contains("prasarbharati.gov.in/wp-content/uploads/2024/", ignoreCase = true) &&
                    !url.contains("akashvani.gov.in/", ignoreCase = true) &&
                    !url.contains("dt89je83l7epy.cloudfront.net/images/", ignoreCase = true) &&
                    !url.contains("1200px-logo_of_air", ignoreCase = true)
            }
            .keys

        val results = HashMap<Int, LogoAuditResult>(stations.size)
        for (station in stations) {
            results[station.id] = auditSingleStation(station, reusedPlaceholderUrls)
        }
        return results
    }

    fun auditSingleStation(
        station: Station,
        reusedPlaceholderUrls: Set<String> = emptySet()
    ): LogoAuditResult {
        val rawLogo = station.logo.trim()
        if (rawLogo.isBlank()) {
            return LogoAuditResult(station.id, LogoStatus.MISSING, "No logo URL assigned")
        }

        val lowerUrl = rawLogo.lowercase()
        val lowerName = station.name.lowercase()
        val isAir = AkashvaniLogoCatalog.isAirStation(station)

        // 1. Invalid scheme or HTML page instead of image
        if (!lowerUrl.startsWith("http://") && !lowerUrl.startsWith("https://")) {
            return LogoAuditResult(station.id, LogoStatus.BROKEN, "Unsupported image URL scheme")
        }
        if (lowerUrl.endsWith(".html") || lowerUrl.endsWith(".htm") || lowerUrl.endsWith(".php")) {
            return LogoAuditResult(station.id, LogoStatus.BROKEN, "URL points to web page instead of image")
        }

        // 2. Known dead 404 URLs from audit
        if (KNOWN_DEAD_URLS.any { lowerUrl.contains(it) }) {
            return LogoAuditResult(station.id, LogoStatus.BROKEN, "Known retired 404 broadcaster asset")
        }

        // 3. Generic host favicons / placeholder URLs
        if (GENERIC_PLACEHOLDER_PATTERNS.any { lowerUrl.contains(it) }) {
            return LogoAuditResult(station.id, LogoStatus.MISMATCHED_PLACEHOLDER, "Generic host favicon or placeholder image")
        }

        // 4. Critical audit fix: Radio Mirchi logo wrongly assigned to non-Mirchi stations (274 in bundled DB!)
        if ((lowerUrl.contains("radiomirchi") || lowerUrl.contains("/mirchi")) && !lowerName.contains("mirchi")) {
            return LogoAuditResult(
                station.id,
                LogoStatus.MISMATCHED_PLACEHOLDER,
                "Wrong station logo (Radio Mirchi artwork assigned to non-Mirchi station)"
            )
        }

        // 5. Generic AIR logo wrongly assigned to non-AIR station
        if ((lowerUrl.endsWith("/air.webp") || lowerUrl.endsWith("/air.jpg")) && !isAir) {
            return LogoAuditResult(
                station.id,
                LogoStatus.MISMATCHED_PLACEHOLDER,
                "All India Radio artwork assigned to non-AIR station"
            )
        }

        // 6. AIR sub-brand mismatch (e.g. generic low-res HTTP air.webp on Vividh Bharati / FM Rainbow / FM Gold)
        if (isAir) {
            val brand = AkashvaniLogoCatalog.detectSubBrand(station.name)
            val isGenericHttpAir = lowerUrl.startsWith("http://") &&
                (lowerUrl.contains("tamilfmradios.com/images/air.webp") || lowerUrl.contains("radio_"))
            if (isGenericHttpAir) {
                return LogoAuditResult(
                    station.id,
                    LogoStatus.MISMATCHED_PLACEHOLDER,
                    "Legacy HTTP directory placeholder for ${brand.label}"
                )
            }
            if (brand == AkashvaniLogoCatalog.AirSubBrand.VIVIDH_BHARATI &&
                !lowerUrl.contains("vividh") && !lowerUrl.contains("vbs")
            ) {
                return LogoAuditResult(
                    station.id,
                    LogoStatus.MISMATCHED_PLACEHOLDER,
                    "Vividh Bharati station using generic AIR logo"
                )
            }
            if (brand == AkashvaniLogoCatalog.AirSubBrand.FM_RAINBOW &&
                !lowerUrl.contains("rainbow")
            ) {
                return LogoAuditResult(
                    station.id,
                    LogoStatus.MISMATCHED_PLACEHOLDER,
                    "FM Rainbow station using generic AIR logo"
                )
            }
            if (brand == AkashvaniLogoCatalog.AirSubBrand.FM_GOLD &&
                !lowerUrl.contains("gold")
            ) {
                return LogoAuditResult(
                    station.id,
                    LogoStatus.MISMATCHED_PLACEHOLDER,
                    "FM Gold station using generic AIR logo"
                )
            }
        }

        // 7. Cross-station placeholder reuse detected across >= 6 unrelated station brands
        if (lowerUrl in reusedPlaceholderUrls) {
            return LogoAuditResult(
                station.id,
                LogoStatus.MISMATCHED_PLACEHOLDER,
                "Reused generic directory placeholder across unrelated stations"
            )
        }

        // 8. Existing logo looks genuine and specific to this station -> preserve it!
        return LogoAuditResult(station.id, LogoStatus.VERIFIED_OFFICIAL, "Existing station logo looks authentic")
    }

    /**
     * Multi-factor logo authenticity scorer (0..100).
     * Matches on station name, frequency, language, country, and city/region.
     * Returns 0 (strict rejection) on frequency mismatch, country conflict, or generic placeholder image URLs.
     */
    fun scoreCandidateMatch(
        station: Station,
        candidateName: String,
        candidateCountryCode: String = "",
        candidateLanguage: String = "",
        candidateState: String = "",
        candidateImageUrl: String
    ): Int {
        val urlLower = candidateImageUrl.trim().lowercase()
        if (urlLower.isBlank()) return 0
        if (!urlLower.startsWith("http://") && !urlLower.startsWith("https://")) return 0
        if (GENERIC_PLACEHOLDER_PATTERNS.any { urlLower.contains(it) }) return 0
        if (KNOWN_DEAD_URLS.any { urlLower.contains(it) }) return 0

        // Never assign a Radio Mirchi image to a non-Mirchi station
        val stLower = station.name.lowercase()
        if ((urlLower.contains("radiomirchi") || urlLower.contains("/mirchi")) && !stLower.contains("mirchi")) {
            return 0
        }

        // 1. Frequency consistency check (strict rejection if both specify different FM frequencies)
        val stFreq = extractFrequency(station.name)
        val candFreq = extractFrequency(candidateName)
        if (stFreq != null && candFreq != null && stFreq != candFreq) {
            return 0
        }

        // 2. Country consistency check (prevent e.g. Indian "FM Gold" matching Australian "94.1FM Gold Coast")
        val expectedCountry = inferCountryCode(station)
        val candCountry = candidateCountryCode.trim().uppercase()
        if (expectedCountry.isNotBlank() && candCountry.isNotBlank() && expectedCountry != candCountry) {
            // Allow diaspora broadcasters only if language + brand strongly match; otherwise reject!
            val langOverlap = hasLanguageOverlap(station, candidateLanguage)
            if (!langOverlap) return 0
        }

        // 3. Brand / station token overlap (ignoring generic words like "radio", "fm", "live")
        val stTokens = meaningfulTokens(station.name)
        val candTokens = meaningfulTokens(candidateName)
        if (stTokens.isEmpty() || candTokens.isEmpty()) return 0

        val exactNormMatch = StationMerger.normalizeKey(station.name) == StationMerger.normalizeKey(candidateName)
        val intersection = stTokens.intersect(candTokens)
        if (intersection.isEmpty() && !exactNormMatch) return 0

        val recall = intersection.size.toDouble() / stTokens.size.toDouble()
        val precision = intersection.size.toDouble() / candTokens.size.toDouble()
        val f1 = if (recall + precision > 0.0) (2.0 * recall * precision) / (recall + precision) else 0.0

        // Require substantial token match so random partial matches are rejected
        if (!exactNormMatch && f1 < 0.45) return 0

        var score = if (exactNormMatch) 65 else (f1 * 58.0).toInt()

        // 4. Frequency exact match bonus
        if (stFreq != null && candFreq != null && stFreq == candFreq) {
            score += 15
        }

        // 5. Regional / city consistency check
        val stRegions = extractRegions("${station.name} ${station.location}")
        val candRegions = extractRegions("$candidateName $candidateState")
        if (stRegions.isNotEmpty() && candRegions.isNotEmpty()) {
            if (stRegions.intersect(candRegions).isNotEmpty()) {
                score += 15
            } else {
                // Conflicting cities (e.g., Delhi vs Mumbai) -> strong penalty
                score -= 35
            }
        }

        // 6. Language consistency bonus
        if (hasLanguageOverlap(station, candidateLanguage)) {
            score += 8
        }

        // 7. Country exact match bonus
        if (expectedCountry.isNotBlank() && candCountry == expectedCountry) {
            score += 10
        }

        // 8. HTTPS preference bonus
        if (urlLower.startsWith("https://")) {
            score += 5
        }

        // 9. Filename / URL token affinity bonus
        val urlPath = try {
            URI(urlLower).path.orEmpty()
        } catch (_: Exception) {
            urlLower
        }
        if (intersection.any { it.length >= 4 && urlPath.contains(it) }) {
            score += 6
        }

        return score.coerceIn(0, 100)
    }

    fun extractFrequency(text: String): String? {
        return FREQ_REGEX.find(text)?.value
    }

    fun meaningfulTokens(name: String): Set<String> {
        val norm = StationMerger.normalizeKey(name)
        if (norm.isBlank()) return emptySet()
        return norm.split(" ")
            .map { it.trim() }
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .toSet()
    }

    fun extractRegions(text: String): Set<String> {
        val norm = StationMerger.normalizeKey(text)
        if (norm.isBlank()) return emptySet()
        return norm.split(" ").filter { it in REGION_TOKENS }.toSet()
    }

    fun inferCountryCode(station: Station): String {
        val loc = "${station.location} ${station.category} ${station.language}".lowercase()
        return when {
            station.isDynamicAir || loc.contains("india") || loc.contains("hindi") ||
                loc.contains("bollywood") || loc.contains("tamil") || loc.contains("telugu") ||
                loc.contains("malayalam") || loc.contains("marathi") || loc.contains("bengali") ||
                loc.contains("gujarati") || loc.contains("kannada") || loc.contains("punjabi") ||
                loc.contains("bhojpuri") || loc.contains("akashvani") -> "IN"
            loc.contains("united kingdom") || loc.contains("uk") || loc.contains("london") || loc.contains("bbc") -> "GB"
            loc.contains("united states") || loc.contains("usa") || loc.contains("new york") || loc.contains("california") -> "US"
            loc.contains("canada") || loc.contains("toronto") || loc.contains("calgary") -> "CA"
            loc.contains("uae") || loc.contains("dubai") || loc.contains("abu dhabi") -> "AE"
            loc.contains("pakistan") || loc.contains("karachi") || loc.contains("lahore") -> "PK"
            loc.contains("australia") || loc.contains("sydney") -> "AU"
            else -> ""
        }
    }

    private fun hasLanguageOverlap(station: Station, candidateLanguage: String): Boolean {
        val cand = candidateLanguage.lowercase().trim()
        if (cand.isBlank()) return false
        val stLang = "${station.language} ${station.category}".lowercase()
        val candParts = NON_ALNUM.replace(cand, " ").split(MULTI_SPACE).filter { it.length >= 3 }
        return candParts.any { stLang.contains(it) }
    }

    private fun primaryBrandToken(name: String): String {
        val tokens = meaningfulTokens(name)
        return tokens.firstOrNull() ?: StationMerger.normalizeKey(name).take(12)
    }

    const val MIN_ACCEPTABLE_MATCH_SCORE = 58
}
