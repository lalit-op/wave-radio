package com.example

import com.example.data.AkashvaniEntry
import com.example.data.Station
import com.example.data.StationMerger
import com.example.logo.AkashvaniLogoCatalog
import com.example.logo.LogoAuditor
import com.example.logo.LogoStatus
import com.example.logo.LogoValidator
import com.example.ui.StationFallbackStyle
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

class StationLogoSystemTest {

    @Test
    fun `bundled stations json has zero mismatched radiomirchi or dead 404 prasar bharati logos and auditor catches broken inputs`() {
        val stationsFile = listOf(
            File("src/main/assets/stations.json"),
            File("app/src/main/assets/stations.json")
        ).first { it.exists() }
        val moshi = Moshi.Builder().build()
        val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val listType = Types.newParameterizedType(List::class.java, mapType)
        val rawMaps = moshi.adapter<List<Map<String, Any?>>>(listType).fromJson(stationsFile.readText(Charsets.UTF_8))!!
        val stations = rawMaps.map { m ->
            Station(
                id = (m["id"] as Number).toInt(),
                name = (m["name"] as? String).orEmpty(),
                url = (m["url"] as? String).orEmpty(),
                logo = (m["logo"] as? String).orEmpty(),
                category = (m["category"] as? String).orEmpty(),
                language = (m["language"] as? String).orEmpty(),
                location = (m["location"] as? String).orEmpty(),
                isDynamicAir = (m["isDynamicAir"] as? Boolean) ?: false
            )
        }

        // Bundled database must now contain ZERO mismatched radiomirchi.webp on non-Mirchi stations,
        // ZERO dead 2020 prasarbharati.gov.in 404 links, and ZERO Google Drive HTML links
        assertEquals(
            0,
            stations.count { it.logo.contains("radiomirchi.webp", ignoreCase = true) && !it.name.contains("mirchi", ignoreCase = true) }
        )
        assertEquals(0, stations.count { it.logo.contains("2020/04/cropped-pblogo-180x180.png") })
        assertEquals(0, stations.count { it.logo.contains("drive.google.com/file") })
        assertEquals(0, stations.count { it.logo.contains("wix.com/favicon.ico") })

        val audit = LogoAuditor.auditAllStations(stations)
        assertEquals(stations.size, audit.size)
        val verifiedCount = audit.values.count { it.status == LogoStatus.VERIFIED_OFFICIAL }
        assertTrue("Expected > 1,200 verified bundled authentic logos, got $verifiedCount", verifiedCount >= 1200)

        // Synthetic check: LogoAuditor still catches mismatched placeholders, dead URLs, and missing logos at runtime
        val syntheticAudit = LogoAuditor.auditAllStations(
            listOf(
                Station(9001, "Bhakti Sangeet", url = "https://x/a.mp3", logo = "http://tamilfmradios.com/images/radiomirchi.webp", category = "Devotional"),
                Station(9002, "Akashvani Delhi", url = "https://x/b.m3u8", logo = "https://prasarbharati.gov.in/wp-content/uploads/2020/04/cropped-pblogo-180x180.png", category = "All India Radio", isDynamicAir = true),
                Station(9003, "Mystery FM", url = "https://x/c.mp3", logo = "", category = "Music")
            )
        )
        assertEquals(LogoStatus.MISMATCHED_PLACEHOLDER, syntheticAudit[9001]?.status)
        assertEquals(LogoStatus.BROKEN, syntheticAudit[9002]?.status)
        assertEquals(LogoStatus.MISSING, syntheticAudit[9003]?.status)
    }

    @Test
    fun `live discovery service resolves authentic logo for Akashvani FM Rainbow Kolkata with real image validation`() = runBlocking {
        val discovery = com.example.logo.LogoDiscoveryService()
        val sample = Station(
            id = 7777,
            name = "Akashvani FM Rainbow Kolkata",
            location = "West Bengal, India",
            url = "https://radio.wavespb.com/live/fmrainbowkolkata/index.m3u8",
            logo = "",
            category = "All India Radio",
            language = "Bengali",
            isDynamicAir = true
        )
        val result = discovery.discoverLogoForStation(sample)
        if (!result.found && (result.failureReason.contains("UnknownHost") || result.failureReason.contains("Timeout"))) {
            return@runBlocking
        }
        assertTrue("Expected authentic logo discovery for AIR FM Rainbow Kolkata", result.found)
        assertTrue("Discovered logo must be HTTPS: ${result.url}", result.url.startsWith("https://"))
        assertTrue("Discovered logo must have >= 48px resolution", result.widthPx >= 48 && result.heightPx >= 48)
    }

    @Test
    fun `strict multi-factor logo scorer rejects frequency, country, and regional city mismatches`() {
        val fmGoldDelhi = Station(
            id = 1,
            name = "AIR FM Gold 106.4 Delhi",
            location = "Delhi, India",
            url = "https://example.com/stream.m3u8",
            logo = "",
            category = "All India Radio",
            language = "Hindi, English",
            isDynamicAir = true
        )

        // Exact match with frequency + country + city + HTTPS -> high score
        val exactScore = LogoAuditor.scoreCandidateMatch(
            station = fmGoldDelhi,
            candidateName = "AIR FM Gold 106.4 Delhi",
            candidateCountryCode = "IN",
            candidateLanguage = "hindi,english",
            candidateState = "Delhi",
            candidateImageUrl = "https://dt89je83l7epy.cloudfront.net/images/fm-gold.jpg"
        )
        assertTrue("Exact match should exceed threshold, got $exactScore", exactScore >= 85)

        // Foreign country + wrong frequency ("94.1FM Gold Coast", Australia) -> strictly rejected (0)
        val foreignMismatch = LogoAuditor.scoreCandidateMatch(
            station = fmGoldDelhi,
            candidateName = "94.1FM Gold Coast",
            candidateCountryCode = "AU",
            candidateLanguage = "english",
            candidateState = "Queensland",
            candidateImageUrl = "https://example.au/goldcoast.png"
        )
        assertEquals("Different frequency must be strictly rejected", 0, foreignMismatch)

        // Generic placeholder avatar URL -> strictly rejected (0)
        val placeholderReject = LogoAuditor.scoreCandidateMatch(
            station = fmGoldDelhi,
            candidateName = "AIR FM Gold 106.4 Delhi",
            candidateCountryCode = "IN",
            candidateImageUrl = "https://ui-avatars.com/api/?name=FM+Gold"
        )
        assertEquals("ui-avatars placeholder must be rejected", 0, placeholderReject)

        // Different city (Mumbai instead of Delhi) -> penalized below acceptance threshold
        val cityMismatch = LogoAuditor.scoreCandidateMatch(
            station = fmGoldDelhi,
            candidateName = "FM Gold Mumbai",
            candidateCountryCode = "IN",
            candidateLanguage = "marathi",
            candidateState = "Mumbai",
            candidateImageUrl = "https://example.in/mumbai.png"
        )
        assertTrue("Conflicting city must score below acceptance threshold, got $cityMismatch", cityMismatch < LogoAuditor.MIN_ACCEPTABLE_MATCH_SCORE)
    }

    @Test
    fun `akashvani logo catalog assigns appropriate official sub-brand and network logos and merger preserves identity`() {
        assertEquals(
            AkashvaniLogoCatalog.OFFICIAL_VIVIDH_BHARATI_PRIMARY,
            AkashvaniLogoCatalog.officialNetworkLogoFor("Vividh Bharati Jaipur")
        )
        assertEquals(
            AkashvaniLogoCatalog.OFFICIAL_VIVIDH_BHARATI_PRIMARY,
            AkashvaniLogoCatalog.officialNetworkLogoFor("VBS Panaji")
        )
        assertEquals(
            AkashvaniLogoCatalog.OFFICIAL_FM_RAINBOW_PRIMARY,
            AkashvaniLogoCatalog.officialNetworkLogoFor("Akashvani FM Rainbow Kolkata")
        )
        assertEquals(
            AkashvaniLogoCatalog.OFFICIAL_FM_GOLD_PRIMARY,
            AkashvaniLogoCatalog.officialNetworkLogoFor("FM Gold Delhi")
        )
        assertEquals(
            AkashvaniLogoCatalog.OFFICIAL_PRASAR_BHARATI_AKASHVANI_SQUARE,
            AkashvaniLogoCatalog.officialNetworkLogoFor("Akashvani Pune")
        )

        // Newly added dynamic AIR stations receive official logos instead of empty strings
        val outcome = StationMerger.mergeAkashvaniIntoStations(
            baseStations = emptyList(),
            akashvaniEntries = listOf(
                AkashvaniEntry("akashvani:epg:999", "Vividh Bharati National", "https://radio.wavespb.com/live/vb/index.m3u8", "NATIONAL", "Hindi", "", "999"),
                AkashvaniEntry("akashvani:epg:998", "Pune", "https://radio.wavespb.com/live/pune/index.m3u8", "MAHARASHTRA", "Marathi", "", "998")
            )
        )
        val vb = outcome.stations.first { it.epgId == "999" }
        val pune = outcome.stations.first { it.epgId == "998" }
        assertEquals(AkashvaniLogoCatalog.OFFICIAL_VIVIDH_BHARATI_PRIMARY, vb.logo)
        assertEquals(AkashvaniLogoCatalog.OFFICIAL_PRASAR_BHARATI_AKASHVANI_SQUARE, pune.logo)
    }

    @Test
    fun `image validator accepts valid PNG and SVG and rejects HTML error pages, tiny favicons, and scripted SVG`() {
        // Construct minimal valid 200x200 PNG header (>200 bytes)
        val validPng = ByteArray(256)
        byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A).copyInto(validPng, 0)
        ByteBuffer.wrap(validPng, 16, 8).putInt(200).putInt(200)
        val pngRes = LogoValidator.inspectImageBytes(validPng, "https://example.com/logo.png", "image/png")
        assertTrue("Valid 200x200 PNG should pass", pngRes.isValid)
        assertEquals(200, pngRes.widthPx)
        assertEquals(200, pngRes.heightPx)

        // Tiny 16x16 favicon PNG -> rejected
        val tinyPng = ByteArray(256)
        byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A).copyInto(tinyPng, 0)
        ByteBuffer.wrap(tinyPng, 16, 8).putInt(16).putInt(16)
        val tinyRes = LogoValidator.inspectImageBytes(tinyPng, "https://example.com/tiny.png", "image/png")
        assertFalse("16x16 favicon must be rejected", tinyRes.isValid)

        // HTML 404 error page masquerading as image -> rejected
        val htmlErr = "<!DOCTYPE html><html><head><title>404 Not Found</title></head><body>Missing</body></html>".repeat(4).toByteArray()
        val htmlRes = LogoValidator.inspectImageBytes(htmlErr, "https://example.com/missing.png", "image/png")
        assertFalse("HTML error page must be rejected", htmlRes.isValid)

        // Clean SVG -> accepted; scripted SVG -> rejected
        val cleanSvg = ("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 100 100\">" + "<circle cx=\"50\" cy=\"50\" r=\"40\"/>".repeat(6) + "</svg>").toByteArray()
        assertTrue(LogoValidator.inspectImageBytes(cleanSvg, "https://example.com/logo.svg", "image/svg+xml").isValid)

        val evilSvg = ("<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script>" + " ".repeat(200) + "</svg>").toByteArray()
        assertFalse(LogoValidator.inspectImageBytes(evilSvg, "https://example.com/evil.svg", "image/svg+xml").isValid)
    }

    @Test
    fun `fallback initials generator produces clean deterministic initials without generic noise`() {
        assertEquals("VB", StationFallbackStyle.extractInitials("Vividh Bharati"))
        assertEquals("MC", StationFallbackStyle.extractInitials("Radio Mirchi Club"))
        assertEquals("AP", StationFallbackStyle.extractInitials("Akashvani Pune"))
        assertEquals("BI", StationFallbackStyle.extractInitials("BIG FM 92.7 India"))
        assertEquals("WR", StationFallbackStyle.extractInitials("   "))
    }

    @Test
    fun `official Akashvani HTTPS logos validate live with real decodable image bytes and sufficient resolution`() = runBlocking {
        val validator = LogoValidator()
        val officialUrls = listOf(
            AkashvaniLogoCatalog.OFFICIAL_PRASAR_BHARATI_AKASHVANI_SQUARE,
            AkashvaniLogoCatalog.OFFICIAL_VIVIDH_BHARATI_PRIMARY,
            AkashvaniLogoCatalog.OFFICIAL_FM_RAINBOW_PRIMARY,
            AkashvaniLogoCatalog.OFFICIAL_FM_GOLD_PRIMARY
        )
        for (url in officialUrls) {
            val res = validator.validateUrl(url)
            if (res.failureReason.contains("UnknownHost") || res.failureReason.contains("SocketTimeout")) {
                return@runBlocking // Skip only if offline
            }
            assertTrue("Official Akashvani logo must validate live: $url (${res.failureReason})", res.isValid)
            assertTrue("Official logo must be HTTPS: ${res.finalUrl}", res.finalUrl.startsWith("https://"))
            assertTrue("Resolution must be >= 48px: ${res.widthPx}x${res.heightPx}", res.widthPx >= 48 && res.heightPx >= 48)
        }
    }
}
