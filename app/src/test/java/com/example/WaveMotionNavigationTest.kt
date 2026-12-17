package com.example

import androidx.compose.ui.graphics.luminance
import com.example.ui.mobile.AppThemeMode
import com.example.ui.mobile.MobileNavTab
import com.example.ui.mobile.MobileWavePalettes
import com.example.ui.mobile.WaveNavMotionMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class WaveMotionNavigationTest {

    @Test
    fun threeNavigationStates_preserveExactTabsLabelsAndFixedPositions() {
        val tabs = MobileNavTab.entries
        assertEquals(3, tabs.size)
        assertEquals(listOf(MobileNavTab.HOME, MobileNavTab.EXPLORE, MobileNavTab.FAVORITES), tabs)
        assertEquals(listOf("Home", "Stations", "Favorites"), tabs.map { it.label })
        assertEquals(listOf("Home", "Stations", "Favorites"), tabs.map { it.accessibilityLabel })
        assertFalse("Profile must never be added to bottom navigation", tabs.any { it.label.equals("Profile", ignoreCase = true) })

        // Fixed symmetric horizontal positions for Home (left), Stations (center), Favorites (right)
        val homeOrigin = WaveNavMotionMath.normalizedOriginForTab(MobileNavTab.HOME)
        val stationsOrigin = WaveNavMotionMath.normalizedOriginForTab(MobileNavTab.EXPLORE)
        val favoritesOrigin = WaveNavMotionMath.normalizedOriginForTab(MobileNavTab.FAVORITES)
        assertEquals(1f / 6f, homeOrigin, 0.0001f)
        assertEquals(0.5f, stationsOrigin, 0.0001f)
        assertEquals(5f / 6f, favoritesOrigin, 0.0001f)
        assertTrue(homeOrigin < stationsOrigin && stationsOrigin < favoritesOrigin)
    }

    @Test
    fun waveEnvelope_peaksAtSelectedIconOriginAndTapersAtBothEdgesForAllThreeTabs() {
        for (tab in MobileNavTab.entries) {
            val origin = WaveNavMotionMath.normalizedOriginForTab(tab)
            val atOrigin = WaveNavMotionMath.waveEnvelope(origin, origin)
            val leftEdge = WaveNavMotionMath.waveEnvelope(0f, origin)
            val rightEdge = WaveNavMotionMath.waveEnvelope(1f, origin)
            val oppositeSide = WaveNavMotionMath.waveEnvelope(if (origin < 0.5f) 0.8f else 0.2f, origin)

            assertEquals("Left edge must taper smoothly to 0 for $tab", 0f, leftEdge, 0.001f)
            assertEquals("Right edge must taper smoothly to 0 for $tab", 0f, rightEdge, 0.001f)
            assertTrue("Wave intensity must peak near $tab origin", atOrigin > oppositeSide)
            assertTrue("Wave must still extend behind other tabs for $tab", oppositeSide > 0.1f)
        }
    }

    @Test
    fun waveHarmonicSpeeds_andTimings_wrapSeamlesslyWithExactSpecConstants() {
        assertEquals(1.20f, WaveNavMotionMath.SELECTED_ICON_SCALE, 0.001f)
        assertEquals(3000, WaveNavMotionMath.COMPASS_ROTATION_DURATION_MS)
        assertTrue(
            "Tab transition duration should stay within 300-400ms",
            WaveNavMotionMath.TAB_TRANSITION_DURATION_MS in 300..400
        )

        // Every harmonic speed must wrap seamlessly from phase = 0 to phase = 2π (zero jumps)
        val sampleDist = 142.5f
        val sampleFreq = 0.032f
        val sampleOffset = 1.15f
        for (speed in WaveNavMotionMath.WAVE_HARMONIC_SPEEDS) {
            assertTrue("Harmonic speed must be positive", speed > 0)
            val yStart = sin(sampleDist * sampleFreq - 0.0 * speed + sampleOffset)
            val yEnd = sin(sampleDist * sampleFreq - (2.0 * PI) * speed + sampleOffset)
            assertEquals("Layer speed $speed must wrap seamlessly at 2π", yStart, yEnd, 1e-6)
        }
    }

    @Test
    fun dynamicThemesAndAllAccentColors_adaptWithoutHardcodingAndMaintainContrast() {
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromWire("light"))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromWire("dark"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromWire("system"))

        val coreAccents = listOf("lavender", "pink", "cyan", "green", "orange", "gold")
        for (isDark in listOf(false, true)) {
            val resolved = coreAccents.map { id -> MobileWavePalettes.resolvePalette(isDark, id) }
            val distinctAccents = resolved.map { it.primaryAccent }.toSet()
            assertEquals("All 6 core accent swatches must resolve distinctly (isDark=$isDark)", 6, distinctAccents.size)

            // Coral and orange map to Sunset orange, never hardcoded purple/lavender
            val lavenderAccent = MobileWavePalettes.resolvePalette(isDark, "lavender").primaryAccent
            val orangeAccent = MobileWavePalettes.resolvePalette(isDark, "orange").primaryAccent
            val coralAccent = MobileWavePalettes.resolvePalette(isDark, "coral").primaryAccent
            assertEquals(coralAccent, orangeAccent)
            assertNotEquals(lavenderAccent, orangeAccent)

            // Verify sufficient contrast between active accent and navigation bar background
            resolved.forEach { palette ->
                val accentLum = palette.primaryAccent.luminance()
                val navBgLum = palette.navBarSurface.luminance()
                assertTrue(
                    "Accent must contrast clearly against navBarSurface (isDark=$isDark)",
                    abs(accentLum - navBgLum) > 0.20f
                )
            }
        }
    }

    @Test
    fun reduceMotionBackgroundAndVisibilityPause_haltAnimationsCleanly() {
        // Active only when visible, foreground resumed, and Reduce Motion is off
        assertTrue(WaveNavMotionMath.shouldAnimateMotion(isBarVisible = true, isLifecycleResumed = true, reduceAnimations = false))
        assertEquals(WaveNavMotionMath.TAB_TRANSITION_DURATION_MS, WaveNavMotionMath.transitionDurationMs(reduceAnimations = false))

        // Reduce Motion enabled -> static highlight, zero transition animation, continuous waves halted
        assertFalse(WaveNavMotionMath.shouldAnimateMotion(isBarVisible = true, isLifecycleResumed = true, reduceAnimations = true))
        assertEquals(0, WaveNavMotionMath.transitionDurationMs(reduceAnimations = true))

        // App backgrounded -> pause animations
        assertFalse(WaveNavMotionMath.shouldAnimateMotion(isBarVisible = true, isLifecycleResumed = false, reduceAnimations = false))

        // Navigation bar hidden (e.g., full-screen Now Playing or Profile sheet open) -> stop animations
        assertFalse(WaveNavMotionMath.shouldAnimateMotion(isBarVisible = false, isLifecycleResumed = true, reduceAnimations = false))
    }
}
