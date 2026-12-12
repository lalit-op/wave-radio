package com.example

import com.example.data.AkashvaniEntry
import com.example.data.AkashvaniSyncService
import com.example.data.Station
import com.example.data.StationMerger
import com.example.data.StreamStatus
import com.example.playback.StreamVerifier
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RadioUpgradeTest {

    @Test
    fun `bundled stations json and import report are consistent and free of duplicate IDs or HTML links`() {
        val stationsFile = listOf(
            File("src/main/assets/stations.json"),
            File("app/src/main/assets/stations.json")
        ).first { it.exists() }
        val reportFile = listOf(
            File("src/main/assets/import_report.json"),
            File("app/src/main/assets/import_report.json")
        ).first { it.exists() }

        val moshi = Moshi.Builder().build()
        val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val listType = Types.newParameterizedType(List::class.java, mapType)

        val stations = moshi.adapter<List<Map<String, Any?>>>(listType)
            .fromJson(stationsFile.readText(Charsets.UTF_8))!!
        val report = moshi.adapter<Map<String, Any?>>(mapType)
            .fromJson(reportFile.readText(Charsets.UTF_8))!!

        val totalReported = (report["totalUniqueBundled"] as Number).toInt()
        assertEquals("stations.json count should match import_report.json", totalReported, stations.size)
        assertTrue("Merged station database should exceed 1,400 unique stations", stations.size >= 1400)

        val seenIds = HashSet<Int>()
        for (obj in stations) {
            val id = (obj["id"] as Number).toInt()
            val name = (obj["name"] as String).trim()
            val url = (obj["url"] as String).trim()
            assertTrue("Duplicate station ID detected: $id", seenIds.add(id))
            assertTrue("Station name must not be blank for id=$id", name.isNotBlank())
            assertTrue(
                "Station URL must be valid http/https audio URL: $url",
                AkashvaniSyncService.isValidAudioStreamUrl(url)
            )
        }
    }

    @Test
    fun `akashvani parser parses live schema and rejects github readme and html pages`() {
        val sampleJson = """
            [
              {
                "name": "Vividh Bharati",
                "stream_url": "https://radio.wavespb.com/live/vividhbharati/index.m3u8",
                "state": "NATIONAL",
                "language": "Hindi",
                "epg_url": "https://example.org/epg/vb",
                "epg_id": "vb_national"
              },
              {
                "name": "Invalid Readme",
                "stream_url": "https://github.com/codito/akashvani/blob/master/README.md",
                "state": "NATIONAL",
                "language": "Hindi",
                "epg_url": "",
                "epg_id": "bad_1"
              },
              {
                "name": "Invalid HTML",
                "stream_url": "https://example.org/player/index.html",
                "state": "DELHI",
                "language": "Hindi",
                "epg_url": "",
                "epg_id": "bad_2"
              }
            ]
        """.trimIndent()

        val parsed = AkashvaniSyncService.parseAkashvaniJson(sampleJson)
        assertEquals(1, parsed.size)
        assertEquals("Vividh Bharati", parsed.first().name)
        assertEquals("akashvani:epg:vb_national", parsed.first().stableKey)
        assertEquals("https://radio.wavespb.com/live/vividhbharati/index.m3u8", parsed.first().streamUrl)

        // Empty or invalid JSON must safely return emptyList (never crash or wipe cache)
        assertTrue(AkashvaniSyncService.parseAkashvaniJson("").isEmpty())
        assertTrue(AkashvaniSyncService.parseAkashvaniJson("<html>404 Not Found</html>").isEmpty())
    }

    @Test
    fun `akashvani merger repairs outdated AIR URL, preserves ID and favorites, and adds new stations deterministically`() {
        val existingNonAir = Station(
            id = 10,
            name = "Radio Mirchi 98.3",
            slogan = "Mirchi Sunnewale Always Khush",
            location = "Mumbai, India",
            url = "https://mirchi.example.com/stream.mp3",
            logo = "https://example.com/mirchi.png",
            color = "#FF6B00",
            category = "Bollywood",
            isFavorite = true,
            source = "existing",
            status = StreamStatus.VERIFIED_WORKING
        )

        val existingOutdatedAir = Station(
            id = 42,
            name = "AIR Vividh Bharati",
            slogan = "Desh Ki Surili Dhadkan",
            location = "Mumbai, India",
            url = "https://air.pc.cdn.bitgravity.com/air/live/pbaudio001/playlist.m3u8",
            logo = "https://example.com/vb.png",
            color = "#FF7A00",
            category = "All India Radio",
            isFavorite = true,
            isDynamicAir = true,
            source = "existing",
            status = StreamStatus.TEMPORARILY_UNAVAILABLE
        )

        val upstreamEntries = listOf(
            AkashvaniEntry(
                stableKey = "akashvani:epg:vb_01",
                name = "Vividh Bharati",
                streamUrl = "https://radio.wavespb.com/live/vividhbharati/index.m3u8",
                state = "NATIONAL",
                language = "Hindi",
                epgUrl = "https://epg.example/vb",
                epgId = "vb_01"
            ),
            AkashvaniEntry(
                stableKey = "akashvani:epg:pune_01",
                name = "FM Gold Mumbai",
                streamUrl = "https://radio.wavespb.com/live/fmgoldmumbai/index.m3u8",
                state = "MAHARASHTRA",
                language = "Hindi, Marathi",
                epgUrl = "",
                epgId = "pune_01"
            ),
            AkashvaniEntry(
                stableKey = "akashvani:epg:delhi_01",
                name = "FM Gold Delhi",
                streamUrl = "https://radio.wavespb.com/live/fmgolddelhi/index.m3u8",
                state = "DELHI",
                language = "Hindi",
                epgUrl = "",
                epgId = "delhi_01"
            )
        )

        val outcome1 = StationMerger.mergeAkashvaniIntoStations(
            baseStations = listOf(existingNonAir, existingOutdatedAir),
            akashvaniEntries = upstreamEntries
        )

        // 2 base + 2 brand-new regional AIR stations = 4 unique stations (no duplicate Vividh Bharati)
        assertEquals(4, outcome1.stations.size)
        assertEquals(1, outcome1.updatedExistingCount)
        assertEquals(2, outcome1.addedNewAirCount)
        assertEquals(1, outcome1.repairedCount)

        // Case A: Non-AIR working station untouched
        val mirchi = outcome1.stations.first { it.id == 10 }
        assertEquals("https://mirchi.example.com/stream.mp3", mirchi.url)
        assertEquals(StreamStatus.VERIFIED_WORKING, mirchi.status)

        // Case B / Dynamic AIR: ID, logo, favorite preserved; URL updated; old URL retained as fallback
        val vb = outcome1.stations.first { it.id == 42 }
        assertEquals("https://radio.wavespb.com/live/vividhbharati/index.m3u8", vb.url)
        assertEquals("https://example.com/vb.png", vb.logo)
        assertTrue(vb.isFavorite)
        assertTrue(vb.alternateUrls.contains("https://air.pc.cdn.bitgravity.com/air/live/pbaudio001/playlist.m3u8"))
        assertEquals(StreamStatus.UNVERIFIED, vb.status)

        // Regional specificity preserved (Mumbai != Delhi)
        val mumbai = outcome1.stations.first { it.name.contains("Mumbai") && it.isDynamicAir }
        val delhi = outcome1.stations.first { it.name.contains("Delhi") && it.isDynamicAir }
        assertNotEquals(mumbai.id, delhi.id)

        // Repeated sync with same upstream keeps deterministic IDs and creates 0 duplicates
        val outcome2 = StationMerger.mergeAkashvaniIntoStations(
            baseStations = outcome1.stations,
            akashvaniEntries = upstreamEntries
        )
        assertEquals(4, outcome2.stations.size)
        assertEquals(0, outcome2.addedNewAirCount)
        assertEquals(mumbai.id, outcome2.stations.first { it.epgId == "pune_01" }.id)
    }

    @Test
    fun `station candidate URLs prefer primary then HTTPS alternates over HTTP alternates`() {
        val station = Station(
            id = 1,
            name = "Test FM",
            slogan = "",
            location = "India",
            url = "https://primary.example/stream.mp3",
            logo = "",
            color = "#00F0FF",
            category = "Music",
            alternateUrls = listOf(
                "http://legacy.example/stream.mp3",
                "https://primary.example/stream.mp3",
                "https://secure-backup.example/stream.aac"
            )
        )

        val candidates = station.allCandidateUrls()
        assertEquals(
            listOf(
                "https://primary.example/stream.mp3",
                "https://secure-backup.example/stream.aac",
                "http://legacy.example/stream.mp3"
            ),
            candidates
        )
    }

    @Test
    fun `stream verifier resolves pls and m3u playlists and rejects unsupported protocols`() = runBlocking {
        val plsBody = """
            [playlist]
            NumberOfEntries=1
            File1=https://stream.example.org:8443/live.aac
            Title1=Test Radio
        """.trimIndent()
        assertEquals(
            "https://stream.example.org:8443/live.aac",
            StreamVerifier.extractUrlFromPls(plsBody)
        )

        val m3uBody = """
            #EXTM3U
            #EXTINF:-1,Classic Hindi
            https://classic.example.org/hindi.mp3
        """.trimIndent()
        assertEquals(
            "https://classic.example.org/hindi.mp3",
            StreamVerifier.extractUrlFromM3u(m3uBody)
        )

        assertNull(StreamVerifier.extractUrlFromPls("[playlist]\nNumberOfEntries=0"))

        val verifier = StreamVerifier()
        val rtmpResult = verifier.probeUrl("rtmp://unsupported.example.com/live")
        assertEquals(StreamStatus.UNSUPPORTED, rtmpResult.status)

        val emptyResult = verifier.probeUrl("   ")
        assertEquals(StreamStatus.PLAYBACK_FAILED, emptyResult.status)
        assertFalse(AkashvaniSyncService.isValidAudioStreamUrl("rtmp://unsupported.example.com/live"))
    }
}
