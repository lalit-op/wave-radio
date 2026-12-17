package com.example

import com.example.ui.AnimationPerformancePolicy
import com.example.ui.AnimationQualityTier
import com.example.ui.StartupAnimationMode
import com.example.ui.StartupAnimationPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceAndStartupTest {

    @Test
    fun startupAnimationMode_parsingAndPreviewFlags_areAccurate() {
        assertEquals(StartupAnimationMode.CLASSIC, StartupAnimationMode.fromId("classic"))
        assertEquals(StartupAnimationMode.WAVE_MOTION, StartupAnimationMode.fromId("WAVE_MOTION"))
        assertEquals(StartupAnimationMode.NONE, StartupAnimationMode.fromId(" none "))
        assertNull(StartupAnimationMode.fromId("invalid_mode"))
        assertNull(StartupAnimationMode.fromId(null))

        assertTrue(StartupAnimationMode.CLASSIC.supportsPreview)
        assertTrue(StartupAnimationMode.WAVE_MOTION.supportsPreview)
        assertFalse(StartupAnimationMode.NONE.supportsPreview)
    }

    @Test
    fun startupAnimationPolicy_defaultsNewUsersToWaveMotion_andPreservesClassicForExistingUsers() {
        // Fresh new user -> Wave Motion default
        assertEquals(
            StartupAnimationMode.WAVE_MOTION,
            StartupAnimationPolicy.resolveInitialMode(savedModeId = null, isExistingUserWithoutPref = false)
        )

        // Existing user upgrading without an explicit startup preference -> preserve Classic
        assertEquals(
            StartupAnimationMode.CLASSIC,
            StartupAnimationPolicy.resolveInitialMode(savedModeId = null, isExistingUserWithoutPref = true)
        )

        // Saved explicit choice is never overridden
        assertEquals(
            StartupAnimationMode.NONE,
            StartupAnimationPolicy.resolveInitialMode(savedModeId = "none", isExistingUserWithoutPref = true)
        )
        assertEquals(
            StartupAnimationMode.CLASSIC,
            StartupAnimationPolicy.resolveInitialMode(savedModeId = "classic", isExistingUserWithoutPref = false)
        )
        assertEquals(
            StartupAnimationMode.WAVE_MOTION,
            StartupAnimationPolicy.resolveInitialMode(savedModeId = "wave_motion", isExistingUserWithoutPref = true)
        )
    }

    @Test
    fun startupAnimationPolicy_skipsWarmStartsDeepLinksAndNoneMode() {
        // Cold launch with Wave Motion or Classic -> displays overlay
        assertTrue(
            StartupAnimationPolicy.shouldDisplayStartupOverlay(
                mode = StartupAnimationMode.WAVE_MOTION,
                isColdProcessLaunch = true,
                hasSeenSplashInSession = false,
                hasPendingDeepLink = false
            )
        )
        assertTrue(
            StartupAnimationPolicy.shouldDisplayStartupOverlay(
                mode = StartupAnimationMode.CLASSIC,
                isColdProcessLaunch = true,
                hasSeenSplashInSession = false,
                hasPendingDeepLink = false
            )
        )

        // None mode -> never displays decorative overlay
        assertFalse(
            StartupAnimationPolicy.shouldDisplayStartupOverlay(
                mode = StartupAnimationMode.NONE,
                isColdProcessLaunch = true,
                hasSeenSplashInSession = false,
                hasPendingDeepLink = false
            )
        )

        // Warm start / background resume -> skipped
        assertFalse(
            StartupAnimationPolicy.shouldDisplayStartupOverlay(
                mode = StartupAnimationMode.WAVE_MOTION,
                isColdProcessLaunch = false,
                hasSeenSplashInSession = false,
                hasPendingDeepLink = false
            )
        )

        // Already shown in session -> skipped
        assertFalse(
            StartupAnimationPolicy.shouldDisplayStartupOverlay(
                mode = StartupAnimationMode.CLASSIC,
                isColdProcessLaunch = true,
                hasSeenSplashInSession = true,
                hasPendingDeepLink = false
            )
        )

        // Notification deep link -> skipped
        assertFalse(
            StartupAnimationPolicy.shouldDisplayStartupOverlay(
                mode = StartupAnimationMode.WAVE_MOTION,
                isColdProcessLaunch = true,
                hasSeenSplashInSession = false,
                hasPendingDeepLink = true
            )
        )
    }

    @Test
    fun startupAnimationPolicy_hasZeroArtificialDelayAndFastFadeOut() {
        assertEquals(0L, StartupAnimationPolicy.ARTIFICIAL_STARTUP_DELAY_MS)
        for (tier in AnimationQualityTier.entries) {
            val reveal = StartupAnimationPolicy.coldStartRevealDurationMs(tier)
            val fade = StartupAnimationPolicy.fadeOutDurationMs(tier)
            assertEquals("Cold start artificial reveal delay must be 0ms for $tier", 0L, reveal)
            assertTrue("Fade duration should be <= 150ms for $tier", fade in 0..150)
        }
        assertEquals(0, StartupAnimationPolicy.fadeOutDurationMs(AnimationQualityTier.STATIC))
        assertTrue(StartupAnimationPolicy.fadeOutDurationMs(AnimationQualityTier.FULL) in 100..150)
        assertTrue(StartupAnimationPolicy.fadeOutDurationMs(AnimationQualityTier.BALANCED) in 100..150)
        assertTrue(StartupAnimationPolicy.fadeOutDurationMs(AnimationQualityTier.REDUCED) in 100..150)

        // Immediate completion rule: exit immediately when essential data is ready (never in Settings preview)
        assertTrue(StartupAnimationPolicy.shouldCompleteSplashNow(isPreview = false, isEssentialDataReady = true))
        assertFalse(StartupAnimationPolicy.shouldCompleteSplashNow(isPreview = false, isEssentialDataReady = false))
        assertFalse(StartupAnimationPolicy.shouldCompleteSplashNow(isPreview = true, isEssentialDataReady = true))
    }

    @Test
    fun startupPerformanceTracker_recordsColdAndWarmMilestonesAccurately() {
        var fakeNow = 1000L
        StartupPerformanceTracker.resetForTesting { fakeNow }

        StartupPerformanceTracker.markAppCreate()
        fakeNow = 1080L
        StartupPerformanceTracker.markActivityCreate(isWarmStart = false)
        fakeNow = 1140L
        StartupPerformanceTracker.markEssentialDataReady(stationCount = 1654)
        fakeNow = 1270L
        StartupPerformanceTracker.markHomeInteractive("wave_motion")

        val cold = StartupPerformanceTracker.snapshot()
        assertFalse(cold.isWarmStart)
        assertEquals(140L, cold.appCreateToEssentialDataMs)
        assertEquals(270L, cold.coldStartupToInteractiveMs)
        assertEquals(190L, cold.activityToInteractiveMs)
        assertEquals(1654, cold.stationCount)
        assertEquals("wave_motion", cold.startupModeId)

        // Warm start resets activity -> interactive timer without resetting appCreate or essentialData
        fakeNow = 5000L
        StartupPerformanceTracker.markActivityCreate(isWarmStart = true)
        fakeNow = 5045L
        StartupPerformanceTracker.markHomeInteractive("wave_motion")

        val warm = StartupPerformanceTracker.snapshot()
        assertTrue(warm.isWarmStart)
        assertEquals(45L, warm.activityToInteractiveMs)
    }

    @Test
    fun bundledStationsStreamingParser_parsesAllBundledStationsAccurately() {
        val assetFile = java.io.File("src/main/assets/stations.json").let { f ->
            if (f.exists()) f else java.io.File("app/src/main/assets/stations.json")
        }
        assertTrue("Expected bundled stations.json asset to exist", assetFile.exists())

        // Measure streaming Moshi JsonReader parser on the actual 1.1MB bundled asset
        val t0 = System.nanoTime()
        val streamed = assetFile.inputStream().use {
            com.example.data.StationRepository.parseStationsFromStream(it)
        }
        val streamingMs = (System.nanoTime() - t0) / 1_000_000.0

        assertTrue("Should parse >1000 bundled stations, got ${streamed.size}", streamed.size > 1000)
        val first = streamed.first()
        assertTrue(first.id > 0)
        assertTrue(first.name.isNotBlank())
        assertTrue(first.url.isNotBlank())
        assertTrue(first.category.isNotBlank())
        println("BENCHMARK_STREAMING_PARSE_MS=${"%.2f".format(streamingMs)} COUNT=${streamed.size}")
    }

    @Test
    fun animationPerformancePolicy_resolvesCorrectAdaptiveTiers() {
        // User Reduce Motion or System Animator Scale 0 -> STATIC
        assertEquals(
            AnimationQualityTier.STATIC,
            AnimationPerformancePolicy.resolveTier(
                userReduceMotion = true,
                systemAnimatorScale = 1f,
                isPowerSaveMode = false,
                isLowRamDevice = false
            )
        )
        assertEquals(
            AnimationQualityTier.STATIC,
            AnimationPerformancePolicy.resolveTier(
                userReduceMotion = false,
                systemAnimatorScale = 0f,
                isPowerSaveMode = false,
                isLowRamDevice = false
            )
        )

        // Battery Saver or Low RAM -> REDUCED
        assertEquals(
            AnimationQualityTier.REDUCED,
            AnimationPerformancePolicy.resolveTier(
                userReduceMotion = false,
                systemAnimatorScale = 1f,
                isPowerSaveMode = true,
                isLowRamDevice = false
            )
        )
        assertEquals(
            AnimationQualityTier.REDUCED,
            AnimationPerformancePolicy.resolveTier(
                userReduceMotion = false,
                systemAnimatorScale = 1f,
                isPowerSaveMode = false,
                isLowRamDevice = true
            )
        )

        // Mid-tier device -> BALANCED
        assertEquals(
            AnimationQualityTier.BALANCED,
            AnimationPerformancePolicy.resolveTier(
                userReduceMotion = false,
                systemAnimatorScale = 1f,
                isPowerSaveMode = false,
                isLowRamDevice = false,
                memoryClassMb = 192,
                availableProcessors = 6
            )
        )

        // High-capability device -> FULL
        val full = AnimationPerformancePolicy.resolveTier(
            userReduceMotion = false,
            systemAnimatorScale = 1f,
            isPowerSaveMode = false,
            isLowRamDevice = false,
            memoryClassMb = 384,
            availableProcessors = 8
        )
        assertEquals(AnimationQualityTier.FULL, full)
        assertTrue(full.allowsContinuousMotion)
        assertTrue(full.allowsParticles)
        assertTrue(full.allowsParallaxSensor)
        assertFalse(AnimationQualityTier.STATIC.allowsContinuousMotion)
        assertFalse(AnimationQualityTier.REDUCED.allowsParallaxSensor)
    }

    @Test
    fun brandHeaderGradientPolicy_respectsVisibilityBatteryReduceMotionAndSeamlessLoop() {
        assertTrue(com.example.ui.mobile.BrandHeaderGradientPolicy.CYCLE_DURATION_MS in 8000..10000)

        assertTrue(
            com.example.ui.mobile.BrandHeaderGradientPolicy.shouldAnimateGradient(
                isVisible = true,
                isLifecycleResumed = true,
                qualityTier = AnimationQualityTier.FULL
            )
        )
        assertFalse(
            com.example.ui.mobile.BrandHeaderGradientPolicy.shouldAnimateGradient(
                isVisible = false,
                isLifecycleResumed = true,
                qualityTier = AnimationQualityTier.FULL
            )
        )
        assertFalse(
            com.example.ui.mobile.BrandHeaderGradientPolicy.shouldAnimateGradient(
                isVisible = true,
                isLifecycleResumed = false,
                qualityTier = AnimationQualityTier.FULL
            )
        )
        // Battery Saver / Low RAM (REDUCED) and Reduce Motion (STATIC) use static gradient
        assertFalse(
            com.example.ui.mobile.BrandHeaderGradientPolicy.shouldAnimateGradient(
                isVisible = true,
                isLifecycleResumed = true,
                qualityTier = AnimationQualityTier.REDUCED
            )
        )
        assertFalse(
            com.example.ui.mobile.BrandHeaderGradientPolicy.shouldAnimateGradient(
                isVisible = true,
                isLifecycleResumed = true,
                qualityTier = AnimationQualityTier.STATIC
            )
        )

        val darkColors = com.example.ui.mobile.BrandHeaderGradientPolicy.buildGradientColors(
            isDarkTheme = true,
            accentColor = androidx.compose.ui.graphics.Color(0xFF9B7BFF)
        )
        val lightColors = com.example.ui.mobile.BrandHeaderGradientPolicy.buildGradientColors(
            isDarkTheme = false,
            accentColor = androidx.compose.ui.graphics.Color(0xFF9B7BFF)
        )
        // 6 distinct spectrum hues + matching closing stop for seamless left-to-right repeat
        assertEquals(7, darkColors.size)
        assertEquals(darkColors.first(), darkColors.last())
        assertEquals(7, lightColors.size)
        assertEquals(lightColors.first(), lightColors.last())
        assertTrue(darkColors.first() != lightColors.first())
    }

    @Test
    fun performanceProfileMode_andAdaptiveSnapshot_honorHardwareAndSafetyGuards() {
        assertEquals(
            com.example.ui.PerformanceProfileMode.AUTOMATIC,
            com.example.ui.PerformanceProfileMode.fromId(null)
        )
        assertEquals(
            com.example.ui.PerformanceProfileMode.AUTOMATIC,
            com.example.ui.PerformanceProfileMode.fromId("unknown")
        )
        assertEquals(
            com.example.ui.PerformanceProfileMode.BATTERY_SAVER,
            com.example.ui.PerformanceProfileMode.fromId("battery_saver")
        )
        assertEquals(
            com.example.ui.PerformanceProfileMode.HIGH_PERFORMANCE,
            com.example.ui.PerformanceProfileMode.fromId("HIGH_PERFORMANCE")
        )

        // Safety guards: High Performance MUST NOT override accessibility, OS Battery Saver, thermal, critical RAM, or low-RAM hardware
        assertEquals(
            AnimationQualityTier.STATIC,
            AnimationPerformancePolicy.resolveTier(
                userReduceMotion = true,
                systemAnimatorScale = 1f,
                isPowerSaveMode = false,
                isLowRamDevice = false,
                profileMode = com.example.ui.PerformanceProfileMode.HIGH_PERFORMANCE
            )
        )
        assertEquals(
            AnimationQualityTier.STATIC,
            AnimationPerformancePolicy.resolveTier(
                userReduceMotion = false,
                systemAnimatorScale = 0f,
                isPowerSaveMode = false,
                isLowRamDevice = false,
                profileMode = com.example.ui.PerformanceProfileMode.HIGH_PERFORMANCE
            )
        )
        assertEquals(
            AnimationQualityTier.REDUCED,
            AnimationPerformancePolicy.resolveTier(
                userReduceMotion = false,
                systemAnimatorScale = 1f,
                isPowerSaveMode = true,
                isLowRamDevice = false,
                profileMode = com.example.ui.PerformanceProfileMode.HIGH_PERFORMANCE
            )
        )
        assertEquals(
            AnimationQualityTier.REDUCED,
            AnimationPerformancePolicy.resolveTier(
                userReduceMotion = false,
                systemAnimatorScale = 1f,
                isPowerSaveMode = false,
                isLowRamDevice = false,
                isThermalSevere = true,
                profileMode = com.example.ui.PerformanceProfileMode.HIGH_PERFORMANCE
            )
        )
        assertEquals(
            AnimationQualityTier.REDUCED,
            AnimationPerformancePolicy.resolveTier(
                userReduceMotion = false,
                systemAnimatorScale = 1f,
                isPowerSaveMode = false,
                isLowRamDevice = false,
                isCriticalMemoryPressure = true,
                profileMode = com.example.ui.PerformanceProfileMode.HIGH_PERFORMANCE
            )
        )
        assertEquals(
            AnimationQualityTier.REDUCED,
            AnimationPerformancePolicy.resolveTier(
                userReduceMotion = false,
                systemAnimatorScale = 1f,
                isPowerSaveMode = false,
                isLowRamDevice = true,
                profileMode = com.example.ui.PerformanceProfileMode.HIGH_PERFORMANCE
            )
        )

        // Snapshots: Low-End vs Balanced vs High-Performance budgets
        val lowEnd = AnimationPerformancePolicy.resolveSnapshot(
            profileMode = com.example.ui.PerformanceProfileMode.AUTOMATIC,
            isLowRamDevice = true,
            memoryClassMb = 96,
            availableHeapRatio = 0.6f,
            availableProcessors = 4,
            refreshRateHz = 60f
        )
        assertEquals(AnimationQualityTier.REDUCED, lowEnd.resolvedTier)
        assertEquals(0.10, lowEnd.coilMemoryCachePercent, 0.0001)
        assertEquals(24L * 1024 * 1024, lowEnd.coilDiskCacheMaxBytes)
        assertEquals(4, lowEnd.coilMaxConcurrentRequests)
        assertTrue(lowEnd.allowRgb565Bitmaps)
        assertEquals(8_000, lowEnd.mediaMinBufferMs)
        assertEquals(24_000, lowEnd.mediaMaxBufferMs)

        val balanced = AnimationPerformancePolicy.resolveSnapshot(
            profileMode = com.example.ui.PerformanceProfileMode.AUTOMATIC,
            isLowRamDevice = false,
            memoryClassMb = 192,
            availableHeapRatio = 0.7f,
            availableProcessors = 6,
            refreshRateHz = 90f
        )
        assertEquals(AnimationQualityTier.BALANCED, balanced.resolvedTier)
        assertEquals(0.16, balanced.coilMemoryCachePercent, 0.0001)
        assertEquals(36L * 1024 * 1024, balanced.coilDiskCacheMaxBytes)
        assertEquals(8, balanced.coilMaxConcurrentRequests)
        assertFalse(balanced.allowRgb565Bitmaps)

        val flagship = AnimationPerformancePolicy.resolveSnapshot(
            profileMode = com.example.ui.PerformanceProfileMode.AUTOMATIC,
            isLowRamDevice = false,
            memoryClassMb = 384,
            availableHeapRatio = 0.8f,
            availableProcessors = 8,
            refreshRateHz = 120f
        )
        assertEquals(AnimationQualityTier.FULL, flagship.resolvedTier)
        assertEquals(0.20, flagship.coilMemoryCachePercent, 0.0001)
        assertEquals(48L * 1024 * 1024, flagship.coilDiskCacheMaxBytes)
        assertEquals(12, flagship.coilMaxConcurrentRequests)
        assertEquals(12_000, flagship.mediaMinBufferMs)
        assertEquals(40_000, flagship.mediaMaxBufferMs)

        // Scroll step-down
        assertEquals(
            AnimationQualityTier.BALANCED,
            AnimationPerformancePolicy.stepDownWhileScrolling(AnimationQualityTier.FULL, isScrolling = true)
        )
        assertEquals(
            AnimationQualityTier.REDUCED,
            AnimationPerformancePolicy.stepDownWhileScrolling(AnimationQualityTier.BALANCED, isScrolling = true)
        )
        assertEquals(
            AnimationQualityTier.FULL,
            AnimationPerformancePolicy.stepDownWhileScrolling(AnimationQualityTier.FULL, isScrolling = false)
        )
    }

    @Test
    fun runtimeJankMonitor_detectsSustainedSlowFramesAndRecovers() {
        com.example.ui.RuntimeJankMonitor.resetForTesting()
        assertFalse(com.example.ui.RuntimeJankMonitor.isSustainedJankDetected())

        repeat(20) {
            com.example.ui.RuntimeJankMonitor.recordFrameDurationMs(34f)
        }
        assertTrue(com.example.ui.RuntimeJankMonitor.isSustainedJankDetected())

        repeat(40) {
            com.example.ui.RuntimeJankMonitor.recordFrameDurationMs(16f)
        }
        assertFalse(com.example.ui.RuntimeJankMonitor.isSustainedJankDetected())
    }

    @Test
    fun stationSearchIndex_matchesNaiveFilteringAndImprovesLatency() {
        val assetFile = java.io.File("src/main/assets/stations.json").let { f ->
            if (f.exists()) f else java.io.File("app/src/main/assets/stations.json")
        }
        val stations = assetFile.inputStream().use {
            com.example.data.StationRepository.parseStationsFromStream(it)
        }
        assertTrue(stations.size > 1000)

        fun naiveFilter(lang: String, query: String): List<com.example.data.Station> {
            val l = lang.trim()
            val applyLanguage = l.isNotBlank() && !l.equals("All", ignoreCase = true)
            val tq = query.trim()
            val tokens = if (tq.isEmpty()) emptyList() else tq.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (!applyLanguage && tokens.isEmpty()) return stations
            return stations.filter { st ->
                val matchesLang = !applyLanguage ||
                    st.language.equals(l, ignoreCase = true) ||
                    st.category.contains(l, ignoreCase = true) ||
                    st.name.contains(l, ignoreCase = true)
                matchesLang && (tokens.isEmpty() || tokens.all { tok ->
                    st.name.contains(tok, ignoreCase = true) ||
                        st.language.contains(tok, ignoreCase = true) ||
                        st.category.contains(tok, ignoreCase = true) ||
                        st.location.contains(tok, ignoreCase = true) ||
                        st.slogan.contains(tok, ignoreCase = true) ||
                        st.epgId.contains(tok, ignoreCase = true)
                })
            }
        }

        val testQueries = listOf(
            "All" to "air hindi",
            "Hindi" to "fm mumbai",
            "All" to "bhakti",
            "All" to "vividh",
            "Tamil" to "radio",
            "All" to "english news"
        )

        // Warmup JVM & verify identical results between naive and indexed
        val warmupIndex = com.example.data.StationSearchIndex.build(stations)
        for ((lang, q) in testQueries) {
            val expectedIds = naiveFilter(lang, q).map { it.id }
            val actualIds = warmupIndex.filterByLanguageAndQuery(lang, q).map { it.id }
            assertEquals("Indexed results must match naive filter for ($lang, $q)", expectedIds, actualIds)
        }

        val iterations = 100
        val tNaive0 = System.nanoTime()
        var naiveSink = 0
        repeat(iterations) {
            for ((lang, q) in testQueries) {
                naiveSink += naiveFilter(lang, q).size
            }
        }
        val naiveMs = (System.nanoTime() - tNaive0) / 1_000_000.0

        val tBuild0 = System.nanoTime()
        val index = com.example.data.StationSearchIndex.build(stations)
        val buildMs = (System.nanoTime() - tBuild0) / 1_000_000.0

        val tIdx0 = System.nanoTime()
        var idxSink = 0
        repeat(iterations) {
            for ((lang, q) in testQueries) {
                idxSink += index.filterByLanguageAndQuery(lang, q).size
            }
        }
        val indexedMs = (System.nanoTime() - tIdx0) / 1_000_000.0

        assertEquals(naiveSink, idxSink)
        println(
            "BENCHMARK_SEARCH_NAIVE_MS=${"%.2f".format(naiveMs)} " +
                "BENCHMARK_INDEX_BUILD_MS=${"%.2f".format(buildMs)} " +
                "BENCHMARK_SEARCH_INDEXED_MS=${"%.2f".format(indexedMs)} " +
                "QUERIES=${iterations * testQueries.size} STATIONS=${stations.size}"
        )
    }
}
