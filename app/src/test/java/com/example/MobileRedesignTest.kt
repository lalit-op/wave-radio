package com.example

import androidx.compose.ui.graphics.Color
import com.example.ui.mobile.AppThemeMode
import com.example.ui.mobile.MobileBannerTimePeriod
import com.example.ui.mobile.MobileGreetingFormatter
import com.example.ui.mobile.MobileLayoutBreakpoints
import com.example.ui.mobile.MobileNavTab
import com.example.ui.mobile.MobileRadioCategories
import com.example.ui.mobile.MobileStationsLayoutMode
import com.example.ui.mobile.MobileStationsLayoutPolicy
import com.example.ui.mobile.MobileWavePalettes
import com.example.ui.mobile.StationMetadataFormatter
import com.example.ui.mobile.WaveAtmosphereClockFormatter
import com.example.ui.mobile.WaveNavMotionMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MobileRedesignTest {

    @Test
    fun responsiveBreakpointSeparatesMobile767AndDesktop768() {
        listOf(320, 360, 390, 430, 767).forEach { width ->
            assertTrue("Width $width should use Mobile UI", MobileLayoutBreakpoints.isMobileWidth(width))
        }
        listOf(768, 1024, 1440).forEach { width ->
            assertFalse("Width $width should preserve Desktop UI", MobileLayoutBreakpoints.isMobileWidth(width))
        }
    }

    @Test
    fun bannerTimePeriodsCoverAll24HoursAccurately() {
        // 5 AM – 12 PM -> Morning (sunrise)
        for (h in 5..11) {
            assertEquals("Hour $h should be MORNING", MobileBannerTimePeriod.MORNING, MobileBannerTimePeriod.fromHour(h))
        }
        // 12 PM – 5 PM -> Afternoon (bright sun)
        for (h in 12..16) {
            assertEquals("Hour $h should be AFTERNOON", MobileBannerTimePeriod.AFTERNOON, MobileBannerTimePeriod.fromHour(h))
        }
        // 5 PM – 9 PM -> Evening (Crimson Horizon)
        for (h in 17..20) {
            assertEquals("Hour $h should be EVENING", MobileBannerTimePeriod.EVENING, MobileBannerTimePeriod.fromHour(h))
        }
        // 9 PM – 5 AM -> Night (Cosmic Aurora)
        for (h in listOf(21, 22, 23, 0, 1, 2, 3, 4)) {
            assertEquals("Hour $h should be NIGHT", MobileBannerTimePeriod.NIGHT, MobileBannerTimePeriod.fromHour(h))
        }
    }

    @Test
    fun welcomeGreetingPersonalizesRealNameAndFallsBackCleanly() {
        assertEquals("Welcome back, Harshit", MobileGreetingFormatter.formatWelcomeHeadline("Harshit"))
        assertEquals("Welcome back, Harshit", MobileGreetingFormatter.formatWelcomeHeadline("  Harshit Sharma  "))
        assertEquals("Welcome back!", MobileGreetingFormatter.formatWelcomeHeadline(""))
        assertEquals("Welcome back!", MobileGreetingFormatter.formatWelcomeHeadline("User"))
        assertEquals("Welcome back!", MobileGreetingFormatter.formatWelcomeHeadline(null))
    }

    @Test
    fun avatarInitialsExtractCleanUppercaseLetters() {
        assertEquals("HS", MobileGreetingFormatter.extractInitials("Harshit Sharma"))
        assertEquals("HA", MobileGreetingFormatter.extractInitials("Harshit"))
        assertEquals("WR", MobileGreetingFormatter.extractInitials("User"))
        assertEquals("WR", MobileGreetingFormatter.extractInitials(""))
    }

    @Test
    fun lightAndDarkPalettesMatchExactSpecificationTokens() {
        val light = MobileWavePalettes.LightDefault
        assertEquals(Color(0xFFF8F7FB), light.background)
        assertEquals(Color(0xFFFFFFFF), light.surface)
        assertEquals(Color(0xFF7C3AED), light.primaryAccent)
        assertEquals(Color(0xFF171717), light.primaryText)
        assertEquals(Color(0xFF71717A), light.secondaryText)
        assertEquals(Color(0xFFEDE5FA), light.selectedBackground)

        val dark = MobileWavePalettes.DarkDefault
        assertEquals(Color(0xFF101014), dark.background)
        assertEquals(Color(0xFF1A1A21), dark.surface)
        assertEquals(Color(0xFFA78BFA), dark.primaryAccent)
        assertEquals(Color(0xFFF5F5F7), dark.primaryText)
        assertEquals(Color(0xFFA1A1AA), dark.secondaryText)
        assertEquals(Color(0xFF2D2340), dark.selectedBackground)
    }

    @Test
    fun bottomNavigationHasExactlyThreeAccessibleTabsWithExactLabels() {
        val tabs = MobileNavTab.entries
        assertEquals(3, tabs.size)
        assertEquals(listOf(MobileNavTab.HOME, MobileNavTab.EXPLORE, MobileNavTab.FAVORITES), tabs)
        assertEquals(listOf("Home", "Stations", "Favorites"), tabs.map { it.label })
        tabs.forEach { tab ->
            assertTrue(tab.accessibilityLabel.isNotBlank())
        }
    }

    @Test
    fun nowPlayingOnlyExpandsAfterStationSuccessfullyStartsPlaying() {
        val sampleStation = com.example.data.Station(
            id = 101,
            name = "Vividh Bharati",
            url = "https://example.com/stream.m3u8",
            logo = "",
            category = "All India Radio",
            color = "#7C3AED"
        )
        // No station selected -> cannot expand
        assertFalse(com.example.ui.mobile.MobileNowPlayingPolicy.canExpandNowPlaying(null, false, false))
        // Newly selected station still connecting (never started yet) -> cannot expand yet
        assertFalse(com.example.ui.mobile.MobileNowPlayingPolicy.canExpandNowPlaying(sampleStation, false, false))
        // Station actively playing -> can expand
        assertTrue(com.example.ui.mobile.MobileNowPlayingPolicy.canExpandNowPlaying(sampleStation, true, true))
        // Station paused AFTER starting -> retains station and remains expandable
        assertTrue(com.example.ui.mobile.MobileNowPlayingPolicy.canExpandNowPlaying(sampleStation, true, false))
    }

    @Test
    fun adaptiveNowPlayingBackgroundWorksInBothLightAndDarkWithNeutralFallback() {
        val stationWithColor = com.example.data.Station(
            id = 102,
            name = "Radio Mirchi",
            url = "https://example.com/mirchi.mp3",
            logo = "",
            category = "Bollywood",
            color = "#E11D48"
        )
        val stationWithoutColor = stationWithColor.copy(color = "")

        val (lightTop, lightBottom) = com.example.ui.mobile.MobileNowPlayingPolicy.resolveAdaptiveBackground(
            stationWithColor, MobileWavePalettes.LightDefault
        )
        val (darkTop, darkBottom) = com.example.ui.mobile.MobileNowPlayingPolicy.resolveAdaptiveBackground(
            stationWithoutColor, MobileWavePalettes.DarkDefault
        )

        assertTrue(lightTop != Color.Transparent && lightBottom != Color.Transparent)
        assertTrue(darkTop != Color.Transparent && darkBottom != Color.Transparent)
    }

    @Test
    fun themeModeAndCategoriesResolveProperly() {
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromWire("LIGHT"))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromWire("dark"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromWire(null))

        val labels = MobileRadioCategories.defaultCategories.map { it.displayLabel }
        assertTrue(labels.containsAll(listOf("All", "Music", "FM", "AIR", "Hindi", "English", "Punjabi", "Regional", "Devotional", "News")))
    }

    @Test
    fun stationsLayoutMode_defaultsToListAndTogglesPersistently() {
        assertEquals(MobileStationsLayoutMode.LIST, MobileStationsLayoutMode.fromWire(null))
        assertEquals(MobileStationsLayoutMode.LIST, MobileStationsLayoutMode.fromWire(""))
        assertEquals(MobileStationsLayoutMode.LIST, MobileStationsLayoutMode.fromWire("list"))
        assertEquals(MobileStationsLayoutMode.GRID, MobileStationsLayoutMode.fromWire("grid"))
        assertEquals(MobileStationsLayoutMode.GRID, MobileStationsLayoutMode.fromWire("GRID"))
        assertEquals(MobileStationsLayoutMode.GRID, MobileStationsLayoutMode.LIST.toggled())
        assertEquals(MobileStationsLayoutMode.LIST, MobileStationsLayoutMode.GRID.toggled())
    }

    @Test
    fun stationsGridColumns_usesThreeColumnsOnStandardPhonesAndAdaptsToWidth() {
        assertEquals(2, MobileStationsLayoutPolicy.computeGridColumns(280))
        listOf(320, 360, 390, 412, 430, 480).forEach { phoneWidth ->
            assertEquals(
                "Standard phone width ${phoneWidth}dp should render 3 square grid columns",
                3,
                MobileStationsLayoutPolicy.computeGridColumns(phoneWidth)
            )
        }
        assertEquals(4, MobileStationsLayoutPolicy.computeGridColumns(580))
        assertEquals(5, MobileStationsLayoutPolicy.computeGridColumns(720))
    }

    @Test
    fun stationsFilter_combinesLanguageAndMultiFieldSearchWithoutHomeCategoryCoupling() {
        val sample = listOf(
            com.example.data.Station(id = 1, name = "Radio Mirchi 98.3", location = "Mumbai", url = "u1", logo = "", category = "Bollywood", language = "Hindi"),
            com.example.data.Station(id = 2, name = "Vividh Bharati", location = "Delhi", url = "u2", logo = "", category = "AIR", language = "Hindi"),
            com.example.data.Station(id = 3, name = "BBC World Service", location = "London", url = "u3", logo = "", category = "News", language = "English"),
            com.example.data.Station(id = 4, name = "Punjabi Radio USA", location = "Punjab", url = "u4", logo = "", category = "Punjabi", language = "Punjabi")
        )

        // All Languages + empty query returns complete catalog
        assertEquals(4, MobileStationsLayoutPolicy.filterStationsByLanguageAndQuery(sample, "All", "").size)

        // Language filter narrows cleanly
        val hindiOnly = MobileStationsLayoutPolicy.filterStationsByLanguageAndQuery(sample, "Hindi", "")
        assertEquals(listOf(1, 2), hindiOnly.map { it.id })

        // Language + location/name query combine accurately
        val hindiDelhi = MobileStationsLayoutPolicy.filterStationsByLanguageAndQuery(sample, "Hindi", "Delhi")
        assertEquals(listOf(2), hindiDelhi.map { it.id })

        // Multi-token genre + city query across all languages
        val londonNews = MobileStationsLayoutPolicy.filterStationsByLanguageAndQuery(sample, "All", "news london")
        assertEquals(listOf(3), londonNews.map { it.id })
    }

    @Test
    fun waveNavMotionMath_matchesExpansionCompassTimingAndOutwardWaveEnvelope() {
        assertEquals(1.20f, WaveNavMotionMath.SELECTED_ICON_SCALE, 0.001f)
        assertEquals(3000, WaveNavMotionMath.COMPASS_ROTATION_DURATION_MS)

        // Three fixed tab origins positioned symmetrically across the bar
        val homeOrigin = WaveNavMotionMath.normalizedOriginForTab(MobileNavTab.HOME)
        val stationsOrigin = WaveNavMotionMath.normalizedOriginForTab(MobileNavTab.EXPLORE)
        val favoritesOrigin = WaveNavMotionMath.normalizedOriginForTab(MobileNavTab.FAVORITES)
        assertTrue(homeOrigin in 0.1f..0.25f)
        assertEquals(0.5f, stationsOrigin, 0.001f)
        assertTrue(favoritesOrigin in 0.75f..0.9f)

        // Wave envelope peaks at selected icon origin and tapers cleanly to zero at both bar edges
        val centerPeak = WaveNavMotionMath.waveEnvelope(normalizedX = 0.5f, originNormalizedX = 0.5f)
        val midFalloff = WaveNavMotionMath.waveEnvelope(normalizedX = 0.25f, originNormalizedX = 0.5f)
        val leftEdge = WaveNavMotionMath.waveEnvelope(normalizedX = 0f, originNormalizedX = 0.5f)
        val rightEdge = WaveNavMotionMath.waveEnvelope(normalizedX = 1f, originNormalizedX = 0.5f)
        assertTrue("Envelope should peak at origin", centerPeak > midFalloff)
        assertEquals(0f, leftEdge, 0.001f)
        assertEquals(0f, rightEdge, 0.001f)
    }

    @Test
    fun waveAtmosphereClockFormatter_formats12HourWithoutAmPmOrSeconds() {
        assertEquals("12:05", WaveAtmosphereClockFormatter.format12HourNoAmPm(0, 5))
        assertEquals("8:30", WaveAtmosphereClockFormatter.format12HourNoAmPm(8, 30))
        assertEquals("12:00", WaveAtmosphereClockFormatter.format12HourNoAmPm(12, 0))
        assertEquals("2:45", WaveAtmosphereClockFormatter.format12HourNoAmPm(14, 45))
        assertEquals("9:00", WaveAtmosphereClockFormatter.format12HourNoAmPm(21, 0))
        assertEquals("11:59", WaveAtmosphereClockFormatter.format12HourNoAmPm(23, 59))

        // Must never contain AM, PM, or seconds
        val sample = WaveAtmosphereClockFormatter.format12HourNoAmPm(15, 7)
        assertFalse(sample.contains("AM", ignoreCase = true))
        assertFalse(sample.contains("PM", ignoreCase = true))
        assertEquals(1, sample.count { it == ':' })

        assertEquals("Harshit", WaveAtmosphereClockFormatter.resolveProfileDisplayName("  Harshit  "))
        assertEquals("Listener", WaveAtmosphereClockFormatter.resolveProfileDisplayName(""))
        assertEquals("Listener", WaveAtmosphereClockFormatter.resolveProfileDisplayName("User"))
    }

    @Test
    fun stationMetadataFormatter_formatsDeduplicatesAndNormalizesCategoryAndLanguage() {
        assertEquals("Bollywood / Hindi", StationMetadataFormatter.formatCategoryLanguage("Bollywood", "Hindi"))
        assertEquals("AIR / Hindi", StationMetadataFormatter.formatCategoryLanguage("All India Radio", "Hindi"))
        assertEquals("FM / Tamil", StationMetadataFormatter.formatCategoryLanguage("FM Radio", "Tamil"))
        assertEquals("News / English", StationMetadataFormatter.formatCategoryLanguage("News & Talk", "English"))
        assertEquals("Devotional / Marathi", StationMetadataFormatter.formatCategoryLanguage("Devotional", "Marathi"))

        // Deduplicate identical category & language values (never "Hindi / Hindi")
        assertEquals("Hindi", StationMetadataFormatter.formatCategoryLanguage("Hindi", "Hindi"))
        assertEquals("Punjabi", StationMetadataFormatter.formatCategoryLanguage("punjabi", "Punjabi"))

        // Handle missing, null, undefined, or blank values gracefully with no dangling slashes
        assertEquals("Bollywood", StationMetadataFormatter.formatCategoryLanguage("Bollywood", ""))
        assertEquals("Tamil", StationMetadataFormatter.formatCategoryLanguage("", "Tamil"))
        assertEquals("AIR", StationMetadataFormatter.formatCategoryLanguage("null", "undefined", isDynamicAir = true))
        assertEquals("", StationMetadataFormatter.formatCategoryLanguage("unknown", "null"))
        assertFalse(StationMetadataFormatter.formatCategoryLanguage("FM", null).contains("/"))
    }
}
