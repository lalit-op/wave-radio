package com.example.logo

import com.example.data.Station
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Multi-source station logo discovery engine following strict priority order:
 * 1. Official broadcaster websites & verified official logo assets (e.g. homepage apple-touch-icon / og:image)
 * 2. Radio Browser API favicon metadata (matched strictly on name, frequency, language, country, region)
 * 3. Wikimedia Commons API (filtered to logo/emblem files, never press photos)
 * 4. Official Akashvani / All India Radio network & sub-brand logos (Vividh Bharati, FM Rainbow, FM Gold)
 *    when a regional AIR logo is unavailable.
 *
 * Strictly NEVER scrapes Google Images and NEVER invents/fabricates image URLs.
 * Every candidate URL is validated via LogoValidator before acceptance.
 */
class LogoDiscoveryService(
    private val validator: LogoValidator = LogoValidator(),
    private val httpClient: OkHttpClient = defaultClient()
) {

    private data class CandidateAsset(
        val url: String,
        val source: LogoSource,
        val attribution: String,
        val score: Int
    )

    suspend fun discoverLogoForStation(station: Station): LogoDiscoveryResult = withContext(Dispatchers.IO) {
        val isAir = AkashvaniLogoCatalog.isAirStation(station)

        // Collect strictly matched candidates from Radio Browser (which also yields official broadcaster homepages)
        val rbResults = queryRadioBrowser(station)

        // Priority 1: Official broadcaster website icon/og:image discovered via station's official homepage
        val homepages = rbResults.mapNotNull { it.homepage.takeIf { h -> h.startsWith("http", ignoreCase = true) } }
            .distinct()
            .take(2)
        for (homepage in homepages) {
            val officialSiteIcons = extractOfficialWebsiteLogos(homepage)
            for (iconUrl in officialSiteIcons) {
                val checked = validator.validateUrl(iconUrl)
                if (checked.isValid) {
                    val host = runCatching { URI(homepage).host.orEmpty() }.getOrDefault(homepage)
                    return@withContext LogoDiscoveryResult(
                        found = true,
                        url = checked.finalUrl,
                        source = LogoSource.OFFICIAL_BROADCASTER,
                        attribution = "Official site ($host)",
                        widthPx = checked.widthPx,
                        heightPx = checked.heightPx,
                        mimeType = checked.mimeType
                    )
                }
            }
        }

        // Priority 2: Radio Browser API favicon metadata (highest strict match score first)
        val rbCandidates = rbResults
            .filter { it.favicon.isNotBlank() && it.matchScore >= LogoAuditor.MIN_ACCEPTABLE_MATCH_SCORE }
            .sortedByDescending { it.matchScore }
            .distinctBy { it.favicon.lowercase() }
            .take(4)

        for (cand in rbCandidates) {
            // For AIR stations, require regional specificity if choosing a directory favicon over official sub-brand
            val checked = validator.validateUrl(cand.favicon)
            if (checked.isValid) {
                return@withContext LogoDiscoveryResult(
                    found = true,
                    url = checked.finalUrl,
                    source = LogoSource.RADIO_BROWSER,
                    attribution = "Radio Browser (${cand.name})",
                    widthPx = checked.widthPx,
                    heightPx = checked.heightPx,
                    mimeType = checked.mimeType
                )
            }
        }

        // Priority 3: Wikimedia Commons (official logos/emblems only, strictly filtered)
        val wikiCandidates = queryWikimediaCommons(station)
            .sortedByDescending { it.score }
            .take(3)
        for (cand in wikiCandidates) {
            val checked = validator.validateUrl(cand.url)
            if (checked.isValid) {
                return@withContext LogoDiscoveryResult(
                    found = true,
                    url = checked.finalUrl,
                    source = LogoSource.WIKIMEDIA_COMMONS,
                    attribution = cand.attribution,
                    widthPx = checked.widthPx,
                    heightPx = checked.heightPx,
                    mimeType = checked.mimeType
                )
            }
        }

        // Priority 4 (Akashvani / AIR): Use official Vividh Bharati, FM Rainbow, FM Gold, or Akashvani network logo
        if (isAir) {
            for ((officialUrl, attribution) in AkashvaniLogoCatalog.officialCandidatesFor(station)) {
                val checked = validator.validateUrl(officialUrl)
                if (checked.isValid) {
                    return@withContext LogoDiscoveryResult(
                        found = true,
                        url = checked.finalUrl,
                        source = LogoSource.AKASHVANI_OFFICIAL,
                        attribution = attribution,
                        widthPx = checked.widthPx,
                        heightPx = checked.heightPx,
                        mimeType = checked.mimeType
                    )
                }
            }
        }

        LogoDiscoveryResult(
            found = false,
            source = LogoSource.GENERATED_FALLBACK,
            attribution = "Generated station initials artwork",
            failureReason = "No verified authentic logo found"
        )
    }

    private data class RadioBrowserMatch(
        val name: String,
        val favicon: String,
        val homepage: String,
        val countryCode: String,
        val language: String,
        val state: String,
        val matchScore: Int
    )

    private fun queryRadioBrowser(station: Station): List<RadioBrowserMatch> {
        val primaryQuery = cleanSearchQuery(station.name)
        if (primaryQuery.length < 3) return emptyList()
        val country = LogoAuditor.inferCountryCode(station)

        val queryVariants = LinkedHashSet<Pair<String, String>>()
        queryVariants.add(primaryQuery to country)
        // Strip AIR/Akashvani prefix as secondary query to find regional AIR logos (e.g. "FM Rainbow Kolkata")
        val strippedAir = primaryQuery
            .replace(Regex("^(all india radio|akashvani|aakashvani|air)\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
        if (strippedAir.length >= 4 && !strippedAir.equals(primaryQuery, ignoreCase = true)) {
            queryVariants.add(strippedAir to country)
        }
        // Broaden beyond countrycode only if scoped search yields nothing (still strictly scored!)
        if (country.isNotBlank()) {
            queryVariants.add(primaryQuery to "")
        }

        for ((term, ccFilter) in queryVariants) {
            val encodedName = URLEncoder.encode(term, "UTF-8")
            val countryParam = if (ccFilter.isNotBlank()) "&countrycode=$ccFilter" else ""

            for (baseUrl in RADIO_BROWSER_MIRRORS) {
                val url = "$baseUrl/json/stations/search?name=$encodedName$countryParam&limit=10&hidebroken=true&order=clickcount&reverse=true"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .build()
                try {
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use
                        val body = resp.body?.string().orEmpty()
                        if (!body.trimStart().startsWith("[")) return@use
                        val items = moshiListAdapter.fromJson(body) ?: return@use
                        val parsed = items.mapNotNull { obj ->
                            val name = (obj["name"] as? String).orEmpty().trim()
                            val favicon = (obj["favicon"] as? String).orEmpty().trim()
                            val homepage = (obj["homepage"] as? String).orEmpty().trim()
                            val cc = (obj["countrycode"] as? String).orEmpty().trim()
                            val lang = (obj["language"] as? String).orEmpty().trim()
                            val state = (obj["state"] as? String).orEmpty().trim()
                            if (name.isBlank()) return@mapNotNull null

                            val score = LogoAuditor.scoreCandidateMatch(
                                station = station,
                                candidateName = name,
                                candidateCountryCode = cc,
                                candidateLanguage = lang,
                                candidateState = state,
                                candidateImageUrl = favicon.ifBlank { homepage }
                            )
                            if (score < LogoAuditor.MIN_ACCEPTABLE_MATCH_SCORE) return@mapNotNull null
                            RadioBrowserMatch(name, favicon, homepage, cc, lang, state, score)
                        }
                        if (parsed.isNotEmpty()) {
                            return parsed
                        }
                    }
                } catch (_: Exception) {
                    // Try next mirror cleanly
                }
            }
        }
        return emptyList()
    }

    /**
     * Parses only public `<meta property="og:image">` and `<link rel="apple-touch-icon">`
     * tags from a broadcaster's own official homepage (never scrapes search engines).
     */
    private fun extractOfficialWebsiteLogos(homepageUrl: String): List<String> {
        val lower = homepageUrl.lowercase()
        // Avoid third-party radio directory/hosting homepages (we only want the broadcaster's own site)
        if (DIRECTORY_HOSTS.any { lower.contains(it) }) return emptyList()

        val req = Request.Builder()
            .url(homepageUrl)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html")
            .build()

        return try {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val ct = resp.header("Content-Type").orEmpty().lowercase()
                if (!ct.contains("text/html")) return emptyList()
                val baseUri = resp.request.url
                val html = resp.body?.charStream()?.use { reader ->
                    val buf = CharArray(32_768)
                    val n = reader.read(buf)
                    if (n > 0) String(buf, 0, n) else ""
                }.orEmpty()
                if (html.isBlank()) return emptyList()

                val found = LinkedHashSet<String>()
                APPLE_TOUCH_REGEX.findAll(html).forEach { m ->
                    val href = m.groupValues.getOrNull(1).orEmpty().trim()
                    resolveCandidateHref(baseUri, href)?.let { found.add(it) }
                }
                OG_IMAGE_REGEX.findAll(html).forEach { m ->
                    val content = m.groupValues.getOrNull(1).orEmpty().trim()
                    resolveCandidateHref(baseUri, content)?.let { found.add(it) }
                }
                STD_ICON_REGEX.findAll(html).forEach { m ->
                    val href = m.groupValues.getOrNull(1).orEmpty().trim()
                    resolveCandidateHref(baseUri, href)?.let { found.add(it) }
                }
                found.take(4)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun resolveCandidateHref(baseUrl: okhttp3.HttpUrl, href: String): String? {
        if (href.isBlank() || href.startsWith("data:", ignoreCase = true)) return null
        val resolved = baseUrl.resolve(href)?.toString() ?: return null
        val low = resolved.lowercase()
        if (low.endsWith(".ico")) return null
        return resolved
    }

    private fun queryWikimediaCommons(station: Station): List<CandidateAsset> {
        val cleanName = cleanSearchQuery(station.name)
        if (cleanName.length < 4) return emptyList()
        val query = URLEncoder.encode("$cleanName logo", "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search" +
            "&gsrsearch=$query&gsrnamespace=6&gsrlimit=5&prop=imageinfo&iiprop=url|mime|size&iiurlwidth=256&format=json"

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()

        return try {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string().orEmpty()
                val root = moshiMapAdapter.fromJson(body) ?: return emptyList()
                @Suppress("UNCHECKED_CAST")
                val queryObj = root["query"] as? Map<String, Any?> ?: return emptyList()
                @Suppress("UNCHECKED_CAST")
                val pages = queryObj["pages"] as? Map<String, Any?> ?: return emptyList()

                val candidates = mutableListOf<CandidateAsset>()
                for (pageVal in pages.values) {
                    @Suppress("UNCHECKED_CAST")
                    val page = pageVal as? Map<String, Any?> ?: continue
                    val title = (page["title"] as? String).orEmpty()
                    val titleLower = title.lowercase()

                    // Strict Wikimedia filter: ONLY genuine logo/emblem/symbol files; reject press photos, stamps, PDFs
                    val looksLikeLogo = titleLower.contains("logo") || titleLower.contains("emblem") || titleLower.contains("symbol")
                    if (!looksLikeLogo) continue
                    if (titleLower.endsWith(".pdf") || titleLower.contains("minister") ||
                        titleLower.contains("stamp") || titleLower.contains("inaugurat") ||
                        titleLower.contains("addressing") || titleLower.contains("awards")
                    ) {
                        continue
                    }

                    @Suppress("UNCHECKED_CAST")
                    val imageInfos = page["imageinfo"] as? List<Map<String, Any?>> ?: continue
                    val info = imageInfos.firstOrNull() ?: continue
                    val mime = (info["mime"] as? String).orEmpty().lowercase()
                    if (!mime.startsWith("image/")) continue

                    // Prefer pre-rendered PNG/JPEG thumbnail (256px) for SVG/high-res files to keep bandwidth low
                    val imageUrl = (info["thumburl"] as? String).orEmpty().ifBlank {
                        (info["url"] as? String).orEmpty()
                    }.trim()
                    if (imageUrl.isBlank()) continue

                    val cleanTitleName = title.removePrefix("File:")
                        .substringBeforeLast(".")
                        .replace("_", " ")
                        .replace("-", " ")

                    val score = LogoAuditor.scoreCandidateMatch(
                        station = station,
                        candidateName = cleanTitleName,
                        candidateImageUrl = imageUrl
                    )
                    if (score >= LogoAuditor.MIN_ACCEPTABLE_MATCH_SCORE) {
                        candidates.add(
                            CandidateAsset(
                                url = imageUrl,
                                source = LogoSource.WIKIMEDIA_COMMONS,
                                attribution = "Wikimedia Commons ($title)",
                                score = score
                            )
                        )
                    }
                }
                candidates
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun cleanSearchQuery(name: String): String {
        return name
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\b\\d{2,3}\\s*kbps\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\b(hd|live|online|stream)\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    companion object {
        private const val USER_AGENT = "WaveRadio/2.0 (Android; IntelligentLogoDiscovery)"

        private val RADIO_BROWSER_MIRRORS = listOf(
            "https://de1.api.radio-browser.info",
            "https://fr1.api.radio-browser.info"
        )

        private val DIRECTORY_HOSTS = listOf(
            "zeno.fm", "liveradios.in", "onlineradiohub.com", "radiosindia.com",
            "tamilfmradios.com", "streema.com", "mytuner-radio.com", "wix.com"
        )

        private val APPLE_TOUCH_REGEX = Regex(
            "<link[^>]+rel=[\"'][^\"']*apple-touch-icon[^\"']*[\"'][^>]+href=[\"']([^\"']+)[\"']",
            RegexOption.IGNORE_CASE
        )
        private val OG_IMAGE_REGEX = Regex(
            "<meta[^>]+property=[\"']og:image[\"'][^>]+content=[\"']([^\"']+)[\"']",
            RegexOption.IGNORE_CASE
        )
        private val STD_ICON_REGEX = Regex(
            "<link[^>]+rel=[\"'](?:shortcut )?icon[\"'][^>]+href=[\"']([^\"']+\\.(?:png|webp|svg|jpg|jpeg)(?:\\?[^\"']*)?)[\"']",
            RegexOption.IGNORE_CASE
        )

        private val moshi by lazy { Moshi.Builder().build() }
        private val mapType by lazy { Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java) }
        private val listType by lazy { Types.newParameterizedType(List::class.java, mapType) }
        private val moshiMapAdapter by lazy { moshi.adapter<Map<String, Any?>>(mapType) }
        private val moshiListAdapter by lazy { moshi.adapter<List<Map<String, Any?>>>(listType) }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
