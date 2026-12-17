package com.example

import com.example.data.Station
import com.example.data.StreamStatus
import com.example.firebase.AvatarType
import com.example.firebase.PredefinedAvatar
import com.example.firebase.UserAuthState
import com.example.playback.PlaybackRecoveryPolicy
import com.example.recommendation.LocalRecommendationEngine
import com.example.recommendation.StationListeningRecord
import com.example.recommendation.UserListeningProfile
import com.example.ui.mobile.ArtworkColorSampler
import com.example.ui.mobile.MobileRadioCategories
import com.example.ui.mobile.MobileStationsLayoutMode
import com.example.ui.mobile.ResolvedUserAvatar
import com.example.ui.mobile.UserAvatarPreference
import com.example.ui.mobile.UserAvatarResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM unit tests covering:
 * 1. Fresh launch & active background session restoration, Google avatar resolution,
 *    and shared Stations/Favorites persistent layout preference.
 * 2. Local weighted Recommendation Engine (30/25/20/15/10 weight normalization,
 *    personalization for Hindi/Bollywood, Punjabi, English & Devotional listening,
 *    cold-start diversity, unavailable/current exclusion, deduplication, and discovery).
 */
class SmartAudioAndRecommendationTest {

    // ------------------------------------------------------------------------
    // 1. Session Restoration, Google Profile Avatar & Shared Layout Tests
    // ------------------------------------------------------------------------

    @Test
    fun sessionRestoration_doesNotRestoreStalePausedOrIdleStationOnFreshLaunch() {
        // Stale paused station (hasMediaItem=true, isPlaying=false, playWhenReady=false)
        assertFalse(
            PlaybackRecoveryPolicy.shouldReconnectActiveMediaSession(
                hasMediaItem = true,
                isPlaying = false,
                playWhenReady = false,
                isBuffering = false,
                isIdleOrEnded = false,
                isExplicitlyStopped = false
            )
        )
        // Idle/ended player
        assertFalse(
            PlaybackRecoveryPolicy.shouldReconnectActiveMediaSession(
                hasMediaItem = true,
                isPlaying = false,
                playWhenReady = true,
                isBuffering = false,
                isIdleOrEnded = true,
                isExplicitlyStopped = false
            )
        )
        // Explicitly stopped
        assertFalse(
            PlaybackRecoveryPolicy.shouldReconnectActiveMediaSession(
                hasMediaItem = true,
                isPlaying = true,
                playWhenReady = true,
                isBuffering = false,
                isIdleOrEnded = false,
                isExplicitlyStopped = true
            )
        )
    }

    @Test
    fun sessionRestoration_reconnectsCleanlyToActiveBackgroundPlayback() {
        // Actively playing in background
        assertTrue(
            PlaybackRecoveryPolicy.shouldReconnectActiveMediaSession(
                hasMediaItem = true,
                isPlaying = true,
                playWhenReady = true,
                isBuffering = false,
                isIdleOrEnded = false,
                isExplicitlyStopped = false
            )
        )
        // Actively buffering / connecting in background
        assertTrue(
            PlaybackRecoveryPolicy.shouldReconnectActiveMediaSession(
                hasMediaItem = true,
                isPlaying = false,
                playWhenReady = true,
                isBuffering = true,
                isIdleOrEnded = false,
                isExplicitlyStopped = false
            )
        )
    }

    @Test
    fun taskRemovedPolicy_preservesActiveBackgroundPlaybackAndStopsStalePausedService() {
        // Active background playback stays alive when app is swiped away
        assertTrue(
            PlaybackRecoveryPolicy.shouldKeepServiceAliveOnTaskRemoved(
                backgroundPlaybackEnabled = true,
                hasMediaItem = true,
                isPlaying = true,
                playWhenReady = true,
                isExplicitlyStopped = false
            )
        )
        // Paused session stops service so no stale paused notification lingers
        assertFalse(
            PlaybackRecoveryPolicy.shouldKeepServiceAliveOnTaskRemoved(
                backgroundPlaybackEnabled = true,
                hasMediaItem = true,
                isPlaying = false,
                playWhenReady = false,
                isExplicitlyStopped = false
            )
        )
        // Background playback disabled stops service
        assertFalse(
            PlaybackRecoveryPolicy.shouldKeepServiceAliveOnTaskRemoved(
                backgroundPlaybackEnabled = false,
                hasMediaItem = true,
                isPlaying = true,
                playWhenReady = true,
                isExplicitlyStopped = false
            )
        )
    }

    @Test
    fun userAvatarResolver_enforcesFourTierPriorityAndPredefinedAvatars() {
        val signedInWithPhoto = UserAuthState.SignedIn(
            uid = "u1",
            displayName = "Harshit Verma",
            email = "harshit@example.com",
            photoUrl = "https://lh3.googleusercontent.com/a/avatar123",
            providerId = "google.com"
        )

        // Priority 1: Explicitly customized predefined avatar overrides Google photo
        val wavePref = UserAvatarPreference(
            avatarType = AvatarType.PRESET,
            selectedAvatarId = PredefinedAvatar.WAVE.id,
            cloudPhotoUrl = "https://lh3.googleusercontent.com/a/avatar123"
        )
        assertEquals(
            ResolvedUserAvatar.Preset(PredefinedAvatar.WAVE),
            UserAvatarResolver.resolveAvatar(wavePref, signedInWithPhoto)
        )
        assertEquals("Wave", UserAvatarResolver.currentSelectionLabel(wavePref, signedInWithPhoto))

        // Priority 2: Firebase Authentication Google photo URL when avatarType is GOOGLE
        val googlePref = UserAvatarPreference(
            avatarType = AvatarType.GOOGLE,
            selectedAvatarId = PredefinedAvatar.ECLIPSE.id,
            cloudPhotoUrl = "https://example.com/older-db-photo.jpg"
        )
        assertEquals(
            ResolvedUserAvatar.PhotoUrl(
                url = "https://lh3.googleusercontent.com/a/avatar123",
                fallbackPreset = PredefinedAvatar.ECLIPSE
            ),
            UserAvatarResolver.resolveAvatar(googlePref, signedInWithPhoto)
        )
        assertEquals("Google Photo", UserAvatarResolver.currentSelectionLabel(googlePref, signedInWithPhoto))

        // Priority 3: Valid existing photoURL stored in Firestore record when Firebase Auth photo is absent
        val signedInNoAuthPhoto = signedInWithPhoto.copy(photoUrl = null)
        assertEquals(
            ResolvedUserAvatar.PhotoUrl(
                url = "https://example.com/older-db-photo.jpg",
                fallbackPreset = PredefinedAvatar.ECLIPSE
            ),
            UserAvatarResolver.resolveAvatar(googlePref, signedInNoAuthPhoto)
        )

        // Priority 4: Predefined default avatar (Aurora) when no valid photo URL exists
        val emptyPref = UserAvatarPreference(
            avatarType = AvatarType.GOOGLE,
            selectedAvatarId = "",
            cloudPhotoUrl = ""
        )
        assertEquals(
            ResolvedUserAvatar.Preset(PredefinedAvatar.AURORA),
            UserAvatarResolver.resolveAvatar(emptyPref, signedInNoAuthPhoto)
        )
        assertEquals(
            ResolvedUserAvatar.Preset(PredefinedAvatar.AURORA),
            UserAvatarResolver.resolveAvatar(emptyPref, UserAuthState.SignedOut)
        )

        // All 3 predefined avatars resolve accurately
        assertEquals(PredefinedAvatar.AURORA, PredefinedAvatar.fromId("aurora"))
        assertEquals(PredefinedAvatar.WAVE, PredefinedAvatar.fromId("wave"))
        assertEquals(PredefinedAvatar.ECLIPSE, PredefinedAvatar.fromId("eclipse"))
        assertEquals(PredefinedAvatar.AURORA, PredefinedAvatar.fromIdOrDefault("invalid"))

        // Display name & subtitle resolution
        assertEquals("Harshit Verma", UserAvatarResolver.resolveDisplayName("User", signedInWithPhoto))
        assertEquals("harshit@example.com", UserAvatarResolver.resolveAccountSubtitle(signedInWithPhoto))
        assertEquals("Sign in with Google to sync", UserAvatarResolver.resolveAccountSubtitle(UserAuthState.SignedOut))
    }

    @Test
    fun sharedStationsLayoutMode_defaultsToListAndRoundTripsGrid() {
        assertEquals(MobileStationsLayoutMode.LIST, MobileStationsLayoutMode.fromWire(null))
        assertEquals(MobileStationsLayoutMode.LIST, MobileStationsLayoutMode.fromWire("unknown"))
        assertEquals(MobileStationsLayoutMode.GRID, MobileStationsLayoutMode.LIST.toggled())
        assertEquals(MobileStationsLayoutMode.LIST, MobileStationsLayoutMode.GRID.toggled())
        assertEquals(
            MobileStationsLayoutMode.GRID,
            MobileStationsLayoutMode.fromWire(MobileStationsLayoutMode.GRID.wireValue)
        )
    }

    // ------------------------------------------------------------------------
    // 2. Local Recommendation Engine Weight & Personalization Tests
    // ------------------------------------------------------------------------

    private fun mkStation(
        id: Int,
        name: String,
        location: String,
        category: String,
        language: String,
        isPopular: Boolean = false,
        status: StreamStatus = StreamStatus.VERIFIED_WORKING
    ) = Station(
        id = id,
        name = name,
        location = location,
        url = "https://stream.example/$id",
        logo = "https://logo.example/$id.png",
        category = category,
        language = language,
        isPopular = isPopular,
        status = status
    )

    private fun testCatalog(): List<Station> = listOf(
        mkStation(1, "Radio Mirchi 98.3", "Mumbai", "Bollywood", "Hindi", isPopular = true),
        mkStation(2, "Radio City Hindi", "Mumbai", "Bollywood", "Hindi", isPopular = true),
        mkStation(3, "Red FM 93.5", "Delhi", "Bollywood", "Hindi", isPopular = true),
        mkStation(4, "Fever 104 FM", "Delhi", "Bollywood", "Hindi", isPopular = false),
        mkStation(5, "Punjabi Radio USA", "Punjab", "Punjabi", "Punjabi", isPopular = true),
        mkStation(6, "Radio Haanji", "Chandigarh", "Punjabi", "Punjabi", isPopular = false),
        mkStation(7, "Dhol Radio", "Amritsar", "Punjabi", "Punjabi", isPopular = false),
        mkStation(8, "BBC World Service", "London", "News", "English", isPopular = true),
        mkStation(9, "Capital FM UK", "London", "International", "English", isPopular = true),
        mkStation(10, "KEXP 90.3 FM", "Seattle", "International", "English", isPopular = false),
        mkStation(11, "Bhakti Sangeet FM", "Varanasi", "Devotional", "Hindi", isPopular = true),
        mkStation(12, "Gurbani Kirtan Live", "Amritsar", "Devotional", "Punjabi", isPopular = false),
        mkStation(13, "Vividh Bharati", "Mumbai", "AIR", "Hindi", isPopular = true),
        mkStation(14, "Broken Stream FM", "Mumbai", "Bollywood", "Hindi", isPopular = true, status = StreamStatus.PLAYBACK_FAILED),
        mkStation(15, "Radio Mirchi 98.3", "Mumbai", "Bollywood", "Hindi", isPopular = true) // Duplicate name
    )

    @Test
    fun weights_sumToOne_whenAllSignalsPresentAndWhenSignalsMissing() {
        val full = LocalRecommendationEngine.computeNormalizedWeights(
            hasGenreSignal = true,
            hasLanguageSignal = true,
            hasHistorySignal = true,
            hasFavoriteSignal = true,
            hasDiscoverySignal = true
        )
        assertEquals(0.30, full.genre, 1e-6)
        assertEquals(0.25, full.language, 1e-6)
        assertEquals(0.20, full.history, 1e-6)
        assertEquals(0.15, full.favorites, 1e-6)
        assertEquals(0.10, full.recencyDiscovery, 1e-6)

        // When favorites and history are missing, remaining weights (0.30 + 0.25 + 0.10 = 0.65) redistribute cleanly
        val partial = LocalRecommendationEngine.computeNormalizedWeights(
            hasGenreSignal = true,
            hasLanguageSignal = true,
            hasHistorySignal = false,
            hasFavoriteSignal = false,
            hasDiscoverySignal = true
        )
        assertEquals(0.0, partial.history, 1e-6)
        assertEquals(0.0, partial.favorites, 1e-6)
        assertEquals(1.0, partial.genre + partial.language + partial.recencyDiscovery, 1e-6)
        assertTrue(partial.genre > partial.language && partial.language > partial.recencyDiscovery)
    }

    @Test
    fun recommendations_coldStartProducesBalancedDiverseStationsWithoutDuplicatesOrBroken() {
        val catalog = testCatalog()
        val emptyProfile = UserListeningProfile(profileKey = "new_user")

        val recs = LocalRecommendationEngine.generateRecommendations(
            allStations = catalog,
            favoriteStations = emptyList(),
            profile = emptyProfile,
            currentStationId = 1,
            limit = 8
        )

        assertTrue("Cold-start should return curated recommendations", recs.size >= 6)
        // Must exclude currently playing station (#1) and broken station (#14)
        assertFalse(recs.any { it.id == 1 })
        assertFalse(recs.any { it.id == 14 })
        // Must deduplicate by normalized name
        assertEquals(recs.size, recs.map { it.name.trim().lowercase() }.toSet().size)
        // Must span multiple distinct categories on cold start
        assertTrue(recs.map { it.category }.toSet().size >= 3)
    }

    @Test
    fun recommendations_prioritizePunjabiWhenUserListensToPunjabiStations() {
        val catalog = testCatalog()
        val now = 1_750_000_000_000L
        val punjabiProfile = UserListeningProfile(
            profileKey = "punjabi_listener",
            stationRecords = mapOf(
                5 to StationListeningRecord(
                    stationId = 5,
                    playCount = 6,
                    totalListeningSeconds = 1800L,
                    lastPlayedAtMs = now - 60_000L,
                    category = "Punjabi",
                    language = "Punjabi",
                    location = "Punjab"
                )
            ),
            updatedAtMs = now
        )

        val recs = LocalRecommendationEngine.generateRecommendations(
            allStations = catalog,
            favoriteStations = listOf(catalog.first { it.id == 5 }),
            profile = punjabiProfile,
            currentStationId = 5, // currently playing #5, so #6 and #7 should rise to top
            limit = 6,
            nowMs = now
        )

        assertFalse(recs.any { it.id == 5 })
        assertFalse(recs.any { it.id == 14 })
        val topThreeIds = recs.take(3).map { it.id }
        assertTrue("Unplayed Punjabi station #6 should rank near top", 6 in topThreeIds)
        assertTrue("Unplayed Punjabi station #7 should rank near top", 7 in topThreeIds)
    }

    @Test
    fun recommendations_prioritizeBollywoodHindiWhenUserFavoritesAndPlaysBollywood() {
        val catalog = testCatalog()
        val now = 1_750_000_000_000L
        val bollywoodProfile = UserListeningProfile(
            profileKey = "bollywood_listener",
            stationRecords = mapOf(
                1 to StationListeningRecord(
                    stationId = 1,
                    playCount = 8,
                    totalListeningSeconds = 2400L,
                    lastPlayedAtMs = now - 30_000L,
                    category = "Bollywood",
                    language = "Hindi",
                    location = "Mumbai"
                )
            ),
            updatedAtMs = now
        )

        val recs = LocalRecommendationEngine.generateRecommendations(
            allStations = catalog,
            favoriteStations = listOf(catalog.first { it.id == 1 }),
            profile = bollywoodProfile,
            currentStationId = 1,
            limit = 6,
            nowMs = now
        )

        val topThree = recs.take(3)
        assertTrue(
            "Top suggestions should emphasize Hindi/Bollywood stations",
            topThree.count { it.language.equals("Hindi", ignoreCase = true) } >= 2
        )
        assertFalse("Duplicate Radio Mirchi 98.3 (#15) must not bypass current-station or name dedup", recs.any { it.id == 1 })
    }

    @Test
    fun recommendations_excludeMeaninglessZeroSecondRecords() {
        val profile = UserListeningProfile(
            profileKey = "accidental_tap_user",
            stationRecords = mapOf(
                8 to StationListeningRecord(stationId = 8, playCount = 0, totalListeningSeconds = 3L)
            )
        )
        assertFalse(
            "Accidental <10s tap with 0 confirmed sessions must not count as listening history",
            profile.hasListeningHistory
        )
    }

    // ------------------------------------------------------------------------
    // 3. Now Playing Contextual Recommendation Tests
    // ------------------------------------------------------------------------

    @Test
    fun nowPlayingRecommendations_playingMirchiSuggestsHindiAndBollywoodStations() {
        val catalog = testCatalog()
        val mirchi = catalog.first { it.id == 1 } // Radio Mirchi 98.3 (Bollywood / Hindi)

        val recs = LocalRecommendationEngine.generateNowPlayingRecommendations(
            allStations = catalog,
            currentStation = mirchi,
            favoriteStations = emptyList(),
            profile = UserListeningProfile(),
            limit = 6
        )

        assertFalse("Currently playing station must be excluded", recs.any { it.id == mirchi.id })
        assertFalse("Duplicate-name station #15 must be excluded", recs.any { it.id == 15 })
        assertFalse("Broken station #14 must be excluded", recs.any { it.id == 14 })
        val topThree = recs.take(3)
        assertTrue(
            "Top suggestions for Mirchi should be Hindi/Bollywood stations",
            topThree.all { it.category.equals("Bollywood", ignoreCase = true) && it.language.equals("Hindi", ignoreCase = true) }
        )
    }

    @Test
    fun nowPlayingRecommendations_playingPunjabiSuggestsSimilarPunjabiStations() {
        val catalog = testCatalog()
        val punjabi = catalog.first { it.id == 5 } // Punjabi Radio USA

        val recs = LocalRecommendationEngine.generateNowPlayingRecommendations(
            allStations = catalog,
            currentStation = punjabi,
            favoriteStations = emptyList(),
            profile = UserListeningProfile(),
            limit = 6
        )

        assertFalse(recs.any { it.id == punjabi.id })
        val topTwoIds = recs.take(2).map { it.id }
        assertTrue("Other Punjabi stations (#6, #7) must lead suggestions", 6 in topTwoIds && 7 in topTwoIds)
    }

    @Test
    fun nowPlayingRecommendations_playingBbcSuggestsRelevantEnglishStations() {
        val catalog = testCatalog()
        val bbc = catalog.first { it.id == 8 } // BBC World Service (News / English)

        val recs = LocalRecommendationEngine.generateNowPlayingRecommendations(
            allStations = catalog,
            currentStation = bbc,
            favoriteStations = emptyList(),
            profile = UserListeningProfile(),
            limit = 6
        )

        assertFalse(recs.any { it.id == bbc.id })
        val topTwo = recs.take(2)
        assertTrue(
            "Playing BBC Radio should surface English stations (#9, #10) first",
            topTwo.all { it.language.equals("English", ignoreCase = true) }
        )
    }

    @Test
    fun nowPlayingRecommendations_playingDevotionalSuggestsDevotionalStations() {
        val catalog = testCatalog()
        val bhakti = catalog.first { it.id == 11 } // Bhakti Sangeet FM (Devotional / Hindi)

        val recs = LocalRecommendationEngine.generateNowPlayingRecommendations(
            allStations = catalog,
            currentStation = bhakti,
            favoriteStations = emptyList(),
            profile = UserListeningProfile(),
            limit = 6
        )

        assertFalse(recs.any { it.id == bhakti.id })
        assertEquals(
            "Related devotional station (#12) should rank #1 when playing devotional radio",
            12,
            recs.first().id
        )
    }

    @Test
    fun nowPlayingRecommendations_refreshDynamicallyWhenSwitchingStations() {
        val catalog = testCatalog()
        val mirchi = catalog.first { it.id == 1 }
        val bbc = catalog.first { it.id == 8 }
        val profile = UserListeningProfile()

        val recsForMirchi = LocalRecommendationEngine.generateNowPlayingRecommendations(
            allStations = catalog,
            currentStation = mirchi,
            favoriteStations = emptyList(),
            profile = profile,
            limit = 5
        )
        val recsForBbc = LocalRecommendationEngine.generateNowPlayingRecommendations(
            allStations = catalog,
            currentStation = bbc,
            favoriteStations = emptyList(),
            profile = profile,
            limit = 5
        )

        assertTrue(recsForMirchi.first().language.equals("Hindi", ignoreCase = true))
        assertTrue(recsForBbc.first().language.equals("English", ignoreCase = true))
        assertFalse(recsForMirchi.any { it.id == mirchi.id })
        assertFalse(recsForBbc.any { it.id == bbc.id })
    }

    // ------------------------------------------------------------------------
    // 4. Adaptive Artwork Color Extraction, Sleep Timer & Explore Filter Tests
    // ------------------------------------------------------------------------

    @Test
    fun artworkColorSampler_extractsVibrantDominantColorIgnoringBlackAndWhite() {
        val pureWhite = 0xFFFFFFFF.toInt()
        val pureBlack = 0xFF000000.toInt()
        val vibrantPurple = 0xFF7C3AED.toInt()
        val pixels = intArrayOf(
            pureWhite, pureWhite, pureBlack, pureBlack,
            vibrantPurple, vibrantPurple, vibrantPurple
        )

        val dominant = ArtworkColorSampler.extractDominantArgb(pixels)
        assertNotNull("Expected vibrant color to be extracted", dominant)
        val r = (dominant!! ushr 16) and 0xFF
        val g = (dominant ushr 8) and 0xFF
        val b = dominant and 0xFF
        assertTrue("Expected purple-dominant red/blue channel balance (r=$r, g=$g, b=$b)", b > r && r > g)
    }

    @Test
    fun artworkColorSampler_handlesEmptyAndMonochromePixelsGracefully() {
        assertNull(ArtworkColorSampler.extractDominantArgb(intArrayOf()))
        assertNull(ArtworkColorSampler.extractDominantArgb(intArrayOf(0x00FF0000, 0x0000FF00)))

        val midGray = 0xFF808080.toInt()
        val monochrome = ArtworkColorSampler.extractDominantArgb(intArrayOf(midGray, midGray))
        assertEquals(midGray, monochrome)
    }

    @Test
    fun sleepTimerFormatter_formatsMinutesAndHoursAccurately() {
        assertEquals("00:00", ArtworkColorSampler.formatSleepCountdown(0))
        assertEquals("00:00", ArtworkColorSampler.formatSleepCountdown(-12))
        assertEquals("01:05", ArtworkColorSampler.formatSleepCountdown(65))
        assertEquals("15:00", ArtworkColorSampler.formatSleepCountdown(900))
        assertEquals("1:01:01", ArtworkColorSampler.formatSleepCountdown(3661))
    }

    @Test
    fun exploreGenreCategories_excludeRedundantLanguageFilters() {
        val genreLabels = MobileRadioCategories.exploreGenreCategories.map { it.displayLabel.lowercase() }
        val redundantLanguages = setOf("hindi", "english", "punjabi", "tamil", "telugu", "marathi", "bengali", "kannada", "malayalam", "gujarati")
        assertTrue(
            "Explore genre categories should not duplicate language filter chips",
            genreLabels.none { it in redundantLanguages }
        )
        assertTrue(genreLabels.containsAll(listOf("all", "music", "fm", "air", "bollywood", "devotional", "news")))
    }
}
