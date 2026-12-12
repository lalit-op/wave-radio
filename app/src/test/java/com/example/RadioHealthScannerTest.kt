package com.example

import com.example.data.Station
import com.example.data.StreamStatus
import com.example.scanner.ConcurrencyProfile
import com.example.scanner.ExportFilter
import com.example.scanner.HealthScanStatus
import com.example.scanner.RadioHealthScannerEngine
import com.example.scanner.ScanMode
import com.example.scanner.ScanTarget
import com.example.scanner.ScannerPersistence
import com.example.scanner.ScannerSettings
import com.example.scanner.SilentAudioVerifier
import com.example.scanner.StationHealthRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioHealthScannerTest {

    @Test
    fun `scan modes and concurrency defaults match specification`() {
        val defaultSettings = ScannerSettings()
        assertEquals(ScanMode.STANDARD, defaultSettings.mode)
        assertEquals(60, defaultSettings.effectiveDurationSeconds())
        assertEquals(ConcurrencyProfile.BALANCED, defaultSettings.concurrencyProfile)
        assertEquals(3, defaultSettings.concurrencyProfile.maxConcurrent)

        assertEquals(45, defaultSettings.copy(mode = ScanMode.QUICK).effectiveDurationSeconds())
        assertEquals(120, defaultSettings.copy(mode = ScanMode.DEEP).effectiveDurationSeconds())
        assertEquals(90, defaultSettings.copy(mode = ScanMode.CUSTOM, customDurationSeconds = 90).effectiveDurationSeconds())
        assertEquals(15, defaultSettings.copy(mode = ScanMode.CUSTOM, customDurationSeconds = 2).effectiveDurationSeconds())
    }

    @Test
    fun `prioritized queue orders all 6 tiers accurately and skips healthy stations during incremental scan`() {
        val now = 1_800_000_000_000L
        val oneDayMs = 24L * 3600_000L
        val staleWindow = 3L * oneDayMs

        val healthyRecent = Station(
            id = 1, name = "Healthy FM", url = "https://ok.example/1.mp3", logo = "",
            category = "Bollywood", source = "existing", status = StreamStatus.VERIFIED_WORKING,
            lastVerifiedAt = now - oneDayMs
        )
        val staleHealthy = Station(
            id = 2, name = "Old Verified FM", url = "https://old.example/2.mp3", logo = "",
            category = "Music", source = "existing", status = StreamStatus.VERIFIED_WORKING,
            lastVerifiedAt = now - (10L * oneDayMs)
        )
        val newlyImported = Station(
            id = 3, name = "New Import FM", url = "https://new.example/3.mp3", logo = "",
            category = "Punjabi", source = "master_import", status = StreamStatus.UNVERIFIED
        )
        val unstableStation = Station(
            id = 4, name = "Unstable FM", url = "https://unstable.example/4.mp3", logo = "",
            category = "Hindi", source = "existing", status = StreamStatus.VERIFIED_WORKING
        )
        val outdatedAir = Station(
            id = 5, name = "AIR Vividh Bharati", url = "https://air.pc.cdn.bitgravity.com/air/live/pbaudio001/playlist.m3u8",
            logo = "", category = "All India Radio", isDynamicAir = true, source = "existing",
            status = StreamStatus.UNVERIFIED
        )
        val failedStation = Station(
            id = 6, name = "Broken FM", url = "https://broken.example/6.mp3", logo = "",
            category = "Retro Music", source = "existing", status = StreamStatus.PLAYBACK_FAILED
        )

        val records = mapOf(
            1 to StationHealthRecord(1, healthyRecent.name, healthyRecent.category, healthyRecent.url, HealthScanStatus.VERIFIED_WORKING, lastSuccessfulScanAt = now - oneDayMs),
            2 to StationHealthRecord(2, staleHealthy.name, staleHealthy.category, staleHealthy.url, HealthScanStatus.VERIFIED_WORKING, lastSuccessfulScanAt = now - (10L * oneDayMs)),
            4 to StationHealthRecord(4, unstableStation.name, unstableStation.category, unstableStation.url, HealthScanStatus.UNSTABLE, bufferingEvents = 6),
            6 to StationHealthRecord(6, failedStation.name, failedStation.category, failedStation.url, HealthScanStatus.BROKEN_URL, failureReason = "HTTP 404")
        )

        val allOrdered = RadioHealthScannerEngine.buildPrioritizedQueue(
            stations = listOf(healthyRecent, staleHealthy, newlyImported, unstableStation, outdatedAir, failedStation),
            records = records,
            target = ScanTarget.ALL_STATIONS,
            selectedCategory = "",
            selectedIds = emptySet(),
            incrementalSkipHealthy = false,
            staleThresholdMs = staleWindow,
            nowMs = now
        )

        assertEquals(listOf(6, 5, 4, 3, 2, 1), allOrdered.map { it.id })

        // Incremental scan skips recently verified healthy station (ID 1)
        val incremental = RadioHealthScannerEngine.buildPrioritizedQueue(
            stations = listOf(healthyRecent, staleHealthy, newlyImported, unstableStation, outdatedAir, failedStation),
            records = records,
            target = ScanTarget.ALL_STATIONS,
            selectedCategory = "",
            selectedIds = emptySet(),
            incrementalSkipHealthy = true,
            staleThresholdMs = staleWindow,
            nowMs = now
        )
        assertFalse("Recently verified healthy station should be skipped in incremental scan", incremental.any { it.id == 1 })
        assertEquals(listOf(6, 5, 4, 3, 2), incremental.map { it.id })
    }

    @Test
    fun `alternative url finder merges stored and sibling alternates preferring HTTPS without inventing URLs`() {
        val target = Station(
            id = 10,
            name = "Radio City Hindi",
            url = "https://dead.example/stream.mp3",
            logo = "",
            category = "Hindi",
            alternateUrls = listOf("http://backup-http.example/city.mp3")
        )
        val sibling = Station(
            id = 20,
            name = "Radio City Hindi!",
            url = "https://secure-alt.example/city.aac",
            logo = "",
            category = "Hindi",
            alternateUrls = listOf("https://dead.example/stream.mp3", "https://second-https.example/city.m3u8")
        )
        val unrelated = Station(
            id = 30,
            name = "Radio Mirchi 98.3",
            url = "https://mirchi.example/live.mp3",
            logo = "",
            category = "Bollywood"
        )

        val alts = RadioHealthScannerEngine.findMatchingAlternativeUrls(target, listOf(target, sibling, unrelated))
        assertEquals(
            listOf(
                "https://secure-alt.example/city.aac",
                "https://second-https.example/city.m3u8",
                "http://backup-http.example/city.mp3"
            ),
            alts
        )
    }

    @Test
    fun `json and csv exporters filter accurately and include required fields`() {
        val stations = listOf(
            Station(1, "Alpha, FM", url = "https://alpha.example/live.mp3", logo = "", category = "Bollywood", status = StreamStatus.VERIFIED_WORKING),
            Station(2, "Beta Broken", url = "https://beta.example/dead.mp3", logo = "", category = "Hindi", status = StreamStatus.PLAYBACK_FAILED),
            Station(3, "Gamma Repaired", url = "https://gamma.example/new.m3u8", logo = "", category = "All India Radio", status = StreamStatus.VERIFIED_WORKING),
            Station(4, "Delta Unverified", url = "https://delta.example/live.aac", logo = "", category = "Punjabi", status = StreamStatus.UNVERIFIED)
        )
        val records = mapOf(
            1 to StationHealthRecord(1, "Alpha, FM", "Bollywood", "https://alpha.example/live.mp3", HealthScanStatus.VERIFIED_WORKING, 420L, 60, 0, 1_750_000_000_000L, 0L, 1, "", "None"),
            2 to StationHealthRecord(2, "Beta Broken", "Hindi", "https://beta.example/dead.mp3", HealthScanStatus.BROKEN_URL, 310L, 0, 0, 0L, 1_750_000_000_000L, 0, "HTTP 404", "None"),
            3 to StationHealthRecord(3, "Gamma Repaired", "All India Radio", "https://gamma.example/new.m3u8", HealthScanStatus.AUTOMATICALLY_REPAIRED, 540L, 60, 1, 1_750_000_000_000L, 0L, 2, "", "Repaired via live Akashvani GitHub sync")
        )

        val csvAll = ScannerPersistence.buildExportCsv(stations, records, ExportFilter.ALL)
        assertTrue(csvAll.contains("\"Alpha, FM\""))
        assertTrue(csvAll.contains("https://gamma.example/new.m3u8"))
        assertTrue(csvAll.contains("Automatically Repaired"))
        assertTrue(csvAll.contains("verified_playback_seconds"))

        val jsonBroken = ScannerPersistence.buildExportJson(stations, records, ExportFilter.BROKEN)
        assertTrue(jsonBroken.contains("Beta Broken"))
        assertFalse(jsonBroken.contains("Alpha, FM"))

        val jsonRepaired = ScannerPersistence.buildExportJson(stations, records, ExportFilter.REPAIRED)
        assertTrue(jsonRepaired.contains("Gamma Repaired"))
        assertFalse(jsonRepaired.contains("Beta Broken"))

        val jsonUnverified = ScannerPersistence.buildExportJson(stations, records, ExportFilter.UNVERIFIED)
        assertTrue(jsonUnverified.contains("Delta Unverified"))
        assertFalse(jsonUnverified.contains("Gamma Repaired"))
    }

    @Test
    fun `pre-probe failure classifier maps network restricted, broken, unsupported, and temporary errors accurately`() {
        assertEquals(
            HealthScanStatus.NETWORK_RESTRICTED,
            SilentAudioVerifier.classifyPreProbeFailure(StreamStatus.TEMPORARILY_UNAVAILABLE, "Expired streaming token or forbidden (HTTP 403)")
        )
        assertEquals(
            HealthScanStatus.BROKEN_URL,
            SilentAudioVerifier.classifyPreProbeFailure(StreamStatus.PLAYBACK_FAILED, "HTML webpage returned instead of audio")
        )
        assertEquals(
            HealthScanStatus.UNSUPPORTED_FORMAT,
            SilentAudioVerifier.classifyPreProbeFailure(StreamStatus.UNSUPPORTED, "Unsupported streaming protocol")
        )
        assertEquals(
            HealthScanStatus.TEMPORARILY_UNAVAILABLE,
            SilentAudioVerifier.classifyPreProbeFailure(StreamStatus.TEMPORARILY_UNAVAILABLE, "Connection timeout")
        )
    }
}
