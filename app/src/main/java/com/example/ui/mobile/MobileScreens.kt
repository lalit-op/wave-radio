package com.example.ui.mobile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import android.provider.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Station
import com.example.firebase.UserAuthState
import com.example.playback.WavePlaybackState
import com.example.ui.MainViewModel
import com.example.ui.StationLogoImage

/**
 * Strictly 3 primary navigation destinations for the Mobile Bottom Navigation Bar.
 * Labels ("Home", "Stations", "Favorites") are hidden by default and controlled via
 * Appearance & Customization -> "Show navigation labels".
 */
enum class MobileNavTab(
    val label: String,
    val accessibilityLabel: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    EXPLORE("Stations", "Stations", Icons.Filled.Explore, Icons.Outlined.Explore),
    FAVORITES("Favorites", "Favorites", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder)
}

/**
 * Next-Generation Mobile Shell (used strictly at width <= 767dp).
 * Reuses the single MainViewModel / Media3 playback engine, Firebase auth/sync,
 * and complete 1,654+ station repository without altering the desktop/wide layout.
 */
@Composable
fun MobileWaveRadioShell(
    viewModel: MainViewModel,
    pendingRoute: String? = null,
    isStartupOverlayVisible: Boolean = false,
    onPendingRouteConsumed: () -> Unit = {},
    onOpenWebsite: () -> Unit = {}
) {
    val themeMode by viewModel.themeMode.collectAsState()
    val accentId by viewModel.accentColorId.collectAsState()
    val showNavLabels by viewModel.showMobileNavLabels.collectAsState()
    val playbackPrefs by viewModel.playbackPreferences.collectAsState()
    val currentStation by viewModel.currentStation.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val hasStartedPlaying by viewModel.hasCurrentStationStartedPlaying.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val playbackError by viewModel.playbackErrorMessage.collectAsState()
    val volume by viewModel.volume.collectAsState()
    val sleepTimerRemainingSeconds by viewModel.sleepTimerRemainingSeconds.collectAsState()
    val nowPlayingSuggestedStations by viewModel.nowPlayingSuggestedStations.collectAsState()
    val context = LocalContext.current
    val systemReducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    val effectiveReduceMotion = playbackPrefs.reduceAnimations || systemReducedMotion

    val canExpandNowPlaying = MobileNowPlayingPolicy.canExpandNowPlaying(
        currentStation = currentStation,
        hasCurrentStationStartedPlaying = hasStartedPlaying,
        isPlaying = isPlaying
    )

    var activeTabName by rememberSaveable { mutableStateOf(MobileNavTab.HOME.name) }
    val activeTab = remember(activeTabName) {
        runCatching { MobileNavTab.valueOf(activeTabName) }.getOrDefault(MobileNavTab.HOME)
    }

    var isNowPlayingOpen by rememberSaveable { mutableStateOf(false) }
    var isProfileSheetOpen by rememberSaveable { mutableStateOf(false) }
    var isHomeSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var inspectedStation by remember { mutableStateOf<Station?>(null) }
    val homeListState = rememberLazyListState()
    val exploreListState = rememberLazyListState()
    val favoritesListState = rememberLazyListState()

    // Auto-collapse Now Playing if the active station is explicitly cleared
    LaunchedEffect(currentStation) {
        if (currentStation == null && isNowPlayingOpen) {
            isNowPlayingOpen = false
        }
    }

    // Handle deep links from Android Media3 notification cleanly on mobile
    LaunchedEffect(pendingRoute, canExpandNowPlaying) {
        val route = pendingRoute ?: return@LaunchedEffect
        when (route) {
            "player" -> {
                isProfileSheetOpen = false
                activeTabName = MobileNavTab.HOME.name
                if (canExpandNowPlaying) {
                    isNowPlayingOpen = true
                }
            }
            "home" -> {
                isProfileSheetOpen = false
                isNowPlayingOpen = false
                activeTabName = MobileNavTab.HOME.name
            }
            "stations", "explore" -> {
                isProfileSheetOpen = false
                isNowPlayingOpen = false
                activeTabName = MobileNavTab.EXPLORE.name
            }
            "favorites" -> {
                isProfileSheetOpen = false
                isNowPlayingOpen = false
                activeTabName = MobileNavTab.FAVORITES.name
            }
            "settings", "profile" -> {
                isNowPlayingOpen = false
                isProfileSheetOpen = true
            }
        }
        onPendingRouteConsumed()
    }

    // Predictable Android back button handling: collapse Now Playing before other overlays/exiting
    BackHandler(enabled = isNowPlayingOpen || isProfileSheetOpen || isHomeSearchExpanded || activeTab != MobileNavTab.HOME) {
        when {
            isNowPlayingOpen -> isNowPlayingOpen = false
            isProfileSheetOpen -> isProfileSheetOpen = false
            isHomeSearchExpanded -> {
                isHomeSearchExpanded = false
                viewModel.setSearchQuery("")
            }
            activeTab != MobileNavTab.HOME -> activeTabName = MobileNavTab.HOME.name
        }
    }

    val openNowPlayingIfReady: () -> Unit = {
        if (canExpandNowPlaying) {
            isNowPlayingOpen = true
        }
    }

    MobileWaveTheme(
        themeMode = themeMode,
        accentColorId = accentId
    ) {
        val palette = LocalMobilePalette.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .testTag("mobile_wave_radio_shell")
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = palette.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Show compact now-playing strip ONLY on Explore & Favorites — NEVER duplicate on Home!
                        val showNonHomeStrip = activeTab != MobileNavTab.HOME && currentStation != null
                        AnimatedVisibility(
                            visible = showNonHomeStrip,
                            enter = fadeIn(tween(200)) + expandVertically(),
                            exit = fadeOut(tween(160)) + shrinkVertically()
                        ) {
                            currentStation?.let { st ->
                                MobileCompactBottomPlayerStrip(
                                    station = st,
                                    isPlaying = isPlaying,
                                    isLoading = isLoading,
                                    playbackState = playbackState,
                                    viewModel = viewModel,
                                    onPlayPause = { viewModel.togglePlayPause() },
                                    onRetry = { viewModel.retryCurrentStation() },
                                    onOpenHomePlayer = {
                                        if (canExpandNowPlaying) {
                                            isNowPlayingOpen = true
                                        } else {
                                            activeTabName = MobileNavTab.HOME.name
                                        }
                                    }
                                )
                            }
                        }

                        MobileWaveMotionBottomNavBar(
                            activeTab = activeTab,
                            showLabels = showNavLabels,
                            isBarVisible = !isNowPlayingOpen && !isProfileSheetOpen && !isStartupOverlayVisible,
                            reduceAnimations = effectiveReduceMotion,
                            onSelectTab = { tab ->
                                activeTabName = tab.name
                            }
                        )
                    }
                }
            ) { innerPadding ->
                val transitionMs = if (effectiveReduceMotion) 0 else 220

                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        fadeIn(tween(transitionMs, easing = FastOutSlowInEasing))
                            .togetherWith(fadeOut(tween(transitionMs / 2)))
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding()),
                    label = "mobile_tab_content"
                ) { tab ->
                    when (tab) {
                        MobileNavTab.HOME -> MobileHomeScreen(
                            viewModel = viewModel,
                            listState = homeListState,
                            canExpandNowPlaying = canExpandNowPlaying,
                            isScreenVisible = !isNowPlayingOpen && !isProfileSheetOpen && !isStartupOverlayVisible,
                            reduceAnimations = effectiveReduceMotion,
                            isSearchExpanded = isHomeSearchExpanded,
                            onToggleSearch = { expanded ->
                                isHomeSearchExpanded = expanded
                                if (!expanded) viewModel.setSearchQuery("")
                            },
                            onOpenProfile = { isProfileSheetOpen = true },
                            onOpenExplore = { activeTabName = MobileNavTab.EXPLORE.name },
                            onExpandNowPlaying = openNowPlayingIfReady,
                            onInspectStation = { inspectedStation = it }
                        )

                        MobileNavTab.EXPLORE -> MobileExploreScreen(
                            viewModel = viewModel,
                            listState = exploreListState,
                            canExpandNowPlaying = canExpandNowPlaying,
                            reduceAnimations = effectiveReduceMotion,
                            onOpenProfile = { isProfileSheetOpen = true },
                            onExpandNowPlaying = openNowPlayingIfReady,
                            onInspectStation = { inspectedStation = it }
                        )

                        MobileNavTab.FAVORITES -> MobileFavoritesScreen(
                            viewModel = viewModel,
                            listState = favoritesListState,
                            canExpandNowPlaying = canExpandNowPlaying,
                            isScreenVisible = !isNowPlayingOpen && !isProfileSheetOpen && !isStartupOverlayVisible,
                            reduceAnimations = effectiveReduceMotion,
                            onOpenProfile = { isProfileSheetOpen = true },
                            onNavigateToExplore = { activeTabName = MobileNavTab.EXPLORE.name },
                            onExpandNowPlaying = openNowPlayingIfReady,
                            onInspectStation = { inspectedStation = it }
                        )
                    }
                }
            }

            // Full-Screen Now Playing Overlay (accessible once a station has started playing)
            MobileNowPlayingOverlay(
                visible = isNowPlayingOpen,
                station = currentStation,
                isPlaying = isPlaying,
                isLoading = isLoading,
                playbackState = playbackState,
                playbackErrorMessage = playbackError,
                volume = volume,
                sleepTimerRemainingSeconds = sleepTimerRemainingSeconds,
                suggestedStations = nowPlayingSuggestedStations,
                reduceAnimations = effectiveReduceMotion,
                viewModel = viewModel,
                onCollapse = { isNowPlayingOpen = false },
                onPlayPause = { viewModel.togglePlayPause() },
                onPrev = { viewModel.prevStation() },
                onNext = { viewModel.nextStation() },
                onRetry = { viewModel.retryCurrentStation() },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onVolumeChange = { viewModel.setVolume(it) },
                onSetSleepTimer = { mins -> viewModel.setSleepTimer(mins) },
                onSelectSuggestedStation = { station ->
                    // Seamless switch while keeping Full-Screen Now Playing open
                    viewModel.playStation(station)
                }
            )

            // Unified Profile & Settings Slide-Up Overlay
            UnifiedProfileSettingsOverlay(
                visible = isProfileSheetOpen,
                viewModel = viewModel,
                reduceAnimations = effectiveReduceMotion,
                onDismiss = { isProfileSheetOpen = false },
                onOpenWebsite = onOpenWebsite
            )

            // On-demand Station Details Sheet (long-press on any compact row)
            inspectedStation?.let { station ->
                MobileStationDetailsSheet(
                    station = station,
                    viewModel = viewModel,
                    onDismiss = { inspectedStation = null },
                    onPlay = { viewModel.playStation(station) },
                    onToggleFavorite = {
                        viewModel.toggleFavorite(station.id)
                        inspectedStation = station.copy(isFavorite = !station.isFavorite)
                    }
                )
            }
        }
    }
}

/**
 * Mobile Home Screen following the exact clean content hierarchy:
 * 1. Compact Header (Wave Radio logo + brand | circular profile avatar/initials)
 * 2. Intelligent Dynamic Home Banner (Welcome Banner <-> Integrated Active Radio Player)
 * 3. "Browse Stations" heading + compact Search icon (expands auto-focused search on tap)
 * 4. Horizontally scrollable pill categories
 * 5. Compact station rows (popular/recommended or category/search matches)
 */
@Composable
private fun MobileHomeScreen(
    viewModel: MainViewModel,
    listState: LazyListState,
    canExpandNowPlaying: Boolean,
    isScreenVisible: Boolean,
    reduceAnimations: Boolean,
    isSearchExpanded: Boolean,
    onToggleSearch: (Boolean) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenExplore: () -> Unit,
    onExpandNowPlaying: () -> Unit,
    onInspectStation: (Station) -> Unit
) {
    val palette = LocalMobilePalette.current
    val allStations by viewModel.stations.collectAsState()
    val suggestedStations by viewModel.suggestedStations.collectAsState()
    val recommendedStations by viewModel.recommendedStations.collectAsState()
    val filteredStations by viewModel.filteredStations.collectAsState()
    val currentStation by viewModel.currentStation.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val playbackError by viewModel.playbackErrorMessage.collectAsState()
    val activeCategory by viewModel.activeCategory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()
    val localUserName by viewModel.userName.collectAsState()
    val userAvatarSeed by viewModel.userAvatarSeed.collectAsState()
    val authState by viewModel.userAuthState.collectAsState()
    val avatarPreference by viewModel.userAvatarPreference.collectAsState()

    val effectiveUserName = remember(localUserName, authState) {
        UserAvatarResolver.resolveDisplayName(localUserName, authState)
    }
    val isHomeScrolling by remember(listState) {
        derivedStateOf { listState.isScrollInProgress }
    }

    val isAllCategory = activeCategory.equals("All Stations", ignoreCase = true) ||
        activeCategory.equals("All", ignoreCase = true)

    val displayedStations = remember(
        allStations,
        recommendedStations,
        filteredStations,
        isAllCategory,
        searchQuery
    ) {
        when {
            searchQuery.isNotBlank() -> filteredStations.take(60)
            !isAllCategory -> filteredStations.take(50)
            recommendedStations.isNotEmpty() -> {
                val recIds = recommendedStations.map { it.id }.toSet()
                (recommendedStations + allStations.filter { it.isPopular && it.id !in recIds }).take(30)
            }
            else -> allStations.take(30)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("mobile_home_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Mobile Header
        item(key = "header") {
            MobileWaveHeader(
                userName = effectiveUserName,
                userAvatarSeed = userAvatarSeed,
                authState = authState,
                avatarPreference = avatarPreference,
                isVisible = isScreenVisible,
                reduceAnimations = reduceAnimations,
                isScrolling = isHomeScrolling,
                onProfileClick = onOpenProfile
            )
        }

        // 2. Intelligent Dynamic Home Banner (Dynamic Wave Atmosphere <-> Integrated Active Radio Player)
        item(key = "dynamic_banner") {
            IntelligentHomeBanner(
                currentStation = currentStation,
                userName = effectiveUserName,
                isPlaying = isPlaying,
                isLoading = isLoading,
                canExpandNowPlaying = canExpandNowPlaying,
                playbackState = playbackState,
                playbackErrorMessage = playbackError,
                reduceAnimations = reduceAnimations,
                viewModel = viewModel,
                onPlayPause = { viewModel.togglePlayPause() },
                onPrev = { viewModel.prevStation() },
                onNext = { viewModel.nextStation() },
                onRetry = { viewModel.retryCurrentStation() },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onClearStation = { viewModel.clearCurrentStation() },
                onExpandNowPlaying = onExpandNowPlaying,
                isBannerVisible = isScreenVisible,
                isScrolling = isHomeScrolling,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // 2.5. Suggested for you — compact horizontal carousel strictly above Browse Stations
        if (suggestedStations.isNotEmpty() && searchQuery.isBlank()) {
            item(key = "suggested_for_you") {
                MobileSuggestedForYouSection(
                    stations = suggestedStations,
                    currentStationId = currentStation?.id,
                    isPlaying = isPlaying,
                    viewModel = viewModel,
                    onStationClick = { station ->
                        val isCurrent = currentStation?.id == station.id
                        if (isCurrent) {
                            if (canExpandNowPlaying) onExpandNowPlaying() else viewModel.togglePlayPause()
                        } else {
                            viewModel.playStation(station)
                        }
                    }
                )
            }
        }

        // 3. Browse Stations Heading + Compact Search Icon (NO permanent search input on Home)
        item(key = "browse_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Browse Stations",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        color = palette.primaryText
                    )

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                role = Role.Button,
                                onClick = { onToggleSearch(!isSearchExpanded) }
                            )
                            .semantics {
                                contentDescription = if (isSearchExpanded) "Close station search" else "Search stations"
                            }
                            .testTag("mobile_home_search_icon"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSearchExpanded) palette.selectedBackground else palette.surface
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = if (isSearchExpanded) palette.primaryAccent else palette.primaryText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Expandable auto-focused search input when user taps search icon
                AnimatedVisibility(
                    visible = isSearchExpanded,
                    enter = fadeIn(tween(180)) + expandVertically(),
                    exit = fadeOut(tween(140)) + shrinkVertically()
                ) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        MobileSearchInputField(
                            query = searchQuery,
                            onQueryChange = { viewModel.setSearchQuery(it) },
                            onSubmit = { viewModel.recordRecentSearch(searchQuery) },
                            onClose = { onToggleSearch(false) },
                            autoFocus = true
                        )
                        if (searchQuery.isBlank() && recentSearches.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(recentSearches, key = { it }) { term ->
                                    Surface(
                                        onClick = { viewModel.setSearchQuery(term) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surfaceSubtle
                                    ) {
                                        Text(
                                            text = term,
                                            fontSize = 12.sp,
                                            color = palette.secondaryText,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Horizontally Scrollable Pill Categories
        item(key = "categories") {
            MobileCategoryPillRow(
                selectedFilterKey = activeCategory,
                onSelectCategory = { viewModel.setActiveCategory(it) },
                reduceAnimations = reduceAnimations,
                modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
            )
        }

        // 5. Compact Station Rows
        if (displayedStations.isEmpty()) {
            item(key = "home_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isNotBlank()) {
                            "No stations matching \"$searchQuery\""
                        } else {
                            "No stations found in this category"
                        },
                        fontSize = 14.sp,
                        color = palette.secondaryText,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(displayedStations, key = { it.id }) { station ->
                val isCurrent = currentStation?.id == station.id
                MobileStationRow(
                    station = station,
                    isCurrent = isCurrent,
                    isPlaying = isCurrent && isPlaying,
                    isLoading = isCurrent && isLoading,
                    viewModel = viewModel,
                    onPlayClick = {
                        if (isCurrent) viewModel.togglePlayPause() else viewModel.playStation(station)
                    },
                    onRowClick = {
                        if (isCurrent) {
                            if (canExpandNowPlaying) onExpandNowPlaying() else viewModel.togglePlayPause()
                        } else {
                            viewModel.playStation(station)
                        }
                    },
                    onLongPressDetails = { onInspectStation(station) },
                    reduceAnimations = reduceAnimations,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Subtle Explore All link at bottom of Home feed
            if (allStations.size > displayedStations.size) {
                item(key = "explore_more_link") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surface)
                            .clickable(role = Role.Button, onClick = onOpenExplore)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("mobile_home_explore_all_cta"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Explore all ${allStations.size} stations",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primaryAccent
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open Explore",
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Mobile Stations Screen:
 * Streamlined station discovery with search, Recently Played, horizontally scrollable
 * language filters with a fixed List/Grid layout switch on the far right, and efficient
 * lazy rendering across rectangular list and adaptive square grid layouts.
 * Category filters are intentionally absent here (preserved on the Home screen only).
 */
@Composable
private fun MobileExploreScreen(
    viewModel: MainViewModel,
    listState: LazyListState,
    canExpandNowPlaying: Boolean,
    reduceAnimations: Boolean,
    onOpenProfile: () -> Unit,
    onExpandNowPlaying: () -> Unit,
    onInspectStation: (Station) -> Unit
) {
    val palette = LocalMobilePalette.current
    val haptic = LocalHapticFeedback.current
    val allStations by viewModel.stations.collectAsState()
    val recentlyPlayed by viewModel.recentlyPlayedStations.collectAsState(initial = emptyList())
    val currentStation by viewModel.currentStation.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val layoutMode by viewModel.mobileStationsLayoutMode.collectAsState()
    val localUserName by viewModel.userName.collectAsState()
    val userAvatarSeed by viewModel.userAvatarSeed.collectAsState()
    val authState by viewModel.userAuthState.collectAsState()
    val avatarPreference by viewModel.userAvatarPreference.collectAsState()
    val effectiveUserName = remember(localUserName, authState) {
        UserAvatarResolver.resolveDisplayName(localUserName, authState)
    }

    var selectedLanguage by rememberSaveable { mutableStateOf("All") }

    // Dynamically derived top languages from the actual station collection
    val availableLanguages = remember(allStations) {
        val counts = allStations
            .map { it.language.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(12)
        listOf("All") + counts
    }

    // Debounced, off-main-thread filtering with automatic coroutine cancellation on rapid typing
    // (never runs synchronous filtering on the main thread during composition).
    val finalExploreList by produceState(
        initialValue = if (selectedLanguage == "All" && searchQuery.isBlank()) allStations else emptyList(),
        key1 = allStations,
        key2 = selectedLanguage,
        key3 = searchQuery
    ) {
        if (selectedLanguage == "All" && searchQuery.isBlank()) {
            value = allStations
        } else {
            if (searchQuery.isNotBlank()) {
                kotlinx.coroutines.delay(180L)
            }
            value = withContext(Dispatchers.Default) {
                MobileStationsLayoutPolicy.filterStationsByLanguageAndQuery(allStations, selectedLanguage, searchQuery)
            }
        }
    }

    // Subtle transition when toggling between List and Grid without interrupting playback or losing filters
    val layoutTransitionProgress = remember { Animatable(1f) }
    var lastObservedLayout by remember { mutableStateOf(layoutMode) }
    LaunchedEffect(layoutMode) {
        if (lastObservedLayout != layoutMode) {
            lastObservedLayout = layoutMode
            if (!reduceAnimations) {
                layoutTransitionProgress.snapTo(0.84f)
                layoutTransitionProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                )
            } else {
                layoutTransitionProgress.snapTo(1f)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val gridColumns = MobileStationsLayoutPolicy.computeGridColumns(maxWidth.value.toInt())
        val gridRows = remember(finalExploreList, gridColumns, layoutMode) {
            if (layoutMode == MobileStationsLayoutMode.GRID) {
                finalExploreList.chunked(gridColumns)
            } else {
                emptyList()
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("mobile_explore_screen"),
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(if (layoutMode == MobileStationsLayoutMode.GRID) 10.dp else 8.dp)
        ) {
            item(key = "explore_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Stations",
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                            color = palette.primaryText
                        )
                        Text(
                            text = "${finalExploreList.size} of ${allStations.size} stations",
                            fontSize = 12.5.sp,
                            color = palette.secondaryText
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onOpenProfile)
                            .semantics { contentDescription = "Open profile and settings" },
                        contentAlignment = Alignment.Center
                    ) {
                        MobileUserAvatarCircle(
                            userName = effectiveUserName,
                            userAvatarSeed = userAvatarSeed,
                            authState = authState,
                            avatarPreference = avatarPreference,
                            sizeDp = 36
                        )
                    }
                }
            }

            // Dedicated Search Bar on Stations (~52dp height, subtle borderless surface)
            item(key = "explore_search") {
                MobileSearchInputField(
                    query = searchQuery,
                    onQueryChange = { viewModel.setSearchQuery(it) },
                    onSubmit = { viewModel.recordRecentSearch(searchQuery) },
                    autoFocus = false,
                    placeholder = "Search name, language, genre, location...",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Recently Played accessible cleanly on Stations (borderless subtle surface cards)
            if (recentlyPlayed.isNotEmpty() && searchQuery.isBlank()) {
                item(key = "explore_recently_played") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Recently Played",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.secondaryText,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(recentlyPlayed.take(10), key = { "recent_${it.id}" }) { st ->
                                val isCurrent = currentStation?.id == st.id
                                val metadataSubtitle = remember(st.id, st.category, st.language, st.isDynamicAir) {
                                    StationMetadataFormatter.formatCategoryLanguage(st)
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isCurrent) palette.selectedBackground else palette.surface)
                                        .clickable {
                                            if (isCurrent) viewModel.togglePlayPause() else viewModel.playStation(st)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StationLogoImage(
                                        station = st,
                                        thumbnailSizeDp = 34.dp,
                                        shape = RoundedCornerShape(9.dp),
                                        viewModel = viewModel,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Column(modifier = Modifier.width(114.dp)) {
                                        Text(
                                            text = st.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isCurrent) palette.primaryAccent else palette.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (metadataSubtitle.isNotEmpty()) {
                                            Text(
                                                text = metadataSubtitle,
                                                fontSize = 11.sp,
                                                color = palette.secondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.testTag("mobile_recent_meta_${st.id}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Horizontally Scrollable Language Filters + Fixed Right-Side List/Grid Layout Toggle
            item(key = "explore_languages") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mobile_stations_language_and_layout_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, end = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(availableLanguages, key = { "lang_$it" }) { lang ->
                            val isSel = selectedLanguage == lang
                            Surface(
                                onClick = {
                                    if (!isSel) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    selectedLanguage = lang
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) palette.primaryAccent else palette.surfaceSubtle
                            ) {
                                Text(
                                    text = if (lang == "All") "All Languages" else lang,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSel) palette.onAccent else palette.secondaryText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    // Minimal borderless List/Grid switch fixed on the far right (48dp touch target)
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleMobileStationsLayoutMode()
                        },
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(48.dp)
                            .testTag("mobile_stations_layout_toggle")
                    ) {
                        AnimatedContent(
                            targetState = layoutMode,
                            transitionSpec = {
                                fadeIn(tween(if (reduceAnimations) 0 else 160))
                                    .togetherWith(fadeOut(tween(if (reduceAnimations) 0 else 120)))
                            },
                            label = "stations_layout_toggle_icon"
                        ) { mode ->
                            Icon(
                                imageVector = if (mode == MobileStationsLayoutMode.LIST) {
                                    Icons.Outlined.GridView
                                } else {
                                    Icons.AutoMirrored.Outlined.ViewList
                                },
                                contentDescription = if (mode == MobileStationsLayoutMode.LIST) {
                                    "Switch to grid view"
                                } else {
                                    "Switch to list view"
                                },
                                tint = palette.primaryText,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }

            // Complete filtered station list in Rectangular List or Square Grid view
            if (finalExploreList.isEmpty()) {
                item(key = "explore_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp, horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No stations match the active filters.",
                            fontSize = 14.sp,
                            color = palette.secondaryText
                        )
                    }
                }
            } else if (layoutMode == MobileStationsLayoutMode.LIST) {
                items(finalExploreList, key = { "explore_list_${it.id}" }) { station ->
                    val isCurrent = currentStation?.id == station.id
                    MobileStationRow(
                        station = station,
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && isPlaying,
                        isLoading = isCurrent && isLoading,
                        viewModel = viewModel,
                        onPlayClick = {
                            if (isCurrent) viewModel.togglePlayPause() else viewModel.playStation(station)
                        },
                        onRowClick = {
                            if (isCurrent) {
                                if (canExpandNowPlaying) onExpandNowPlaying() else viewModel.togglePlayPause()
                            } else {
                                viewModel.playStation(station)
                            }
                        },
                        onLongPressDetails = { onInspectStation(station) },
                        reduceAnimations = reduceAnimations,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .graphicsLayer {
                                alpha = layoutTransitionProgress.value
                            }
                    )
                }
            } else {
                items(gridRows, key = { row -> "explore_grid_${row.first().id}" }) { rowStations ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .graphicsLayer {
                                alpha = layoutTransitionProgress.value
                                val s = 0.97f + 0.03f * layoutTransitionProgress.value
                                scaleX = s
                                scaleY = s
                            },
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowStations.forEach { station ->
                            val isCurrent = currentStation?.id == station.id
                            MobileStationGridCard(
                                station = station,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && isPlaying,
                                isLoading = isCurrent && isLoading,
                                viewModel = viewModel,
                                onPlayClick = {
                                    if (isCurrent) viewModel.togglePlayPause() else viewModel.playStation(station)
                                },
                                onCardClick = {
                                    if (isCurrent) {
                                        if (canExpandNowPlaying) onExpandNowPlaying() else viewModel.togglePlayPause()
                                    } else {
                                        viewModel.playStation(station)
                                    }
                                },
                                onLongPressDetails = { onInspectStation(station) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(gridColumns - rowStations.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean Mobile Favorites Screen with saved stations, shared List/Grid layout switch synchronized
 * with the Stations screen, reusable station cards, play controls, remove-from-favorites,
 * and a smooth lifecycle-aware animated empty state.
 */
@Composable
private fun MobileFavoritesScreen(
    viewModel: MainViewModel,
    listState: LazyListState,
    canExpandNowPlaying: Boolean,
    isScreenVisible: Boolean,
    reduceAnimations: Boolean,
    onOpenProfile: () -> Unit,
    onNavigateToExplore: () -> Unit,
    onExpandNowPlaying: () -> Unit,
    onInspectStation: (Station) -> Unit
) {
    val palette = LocalMobilePalette.current
    val haptic = LocalHapticFeedback.current
    val favoriteStations by viewModel.favoriteStations.collectAsState(initial = emptyList())
    val currentStation by viewModel.currentStation.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val layoutMode by viewModel.mobileStationsLayoutMode.collectAsState()
    val localUserName by viewModel.userName.collectAsState()
    val userAvatarSeed by viewModel.userAvatarSeed.collectAsState()
    val authState by viewModel.userAuthState.collectAsState()
    val avatarPreference by viewModel.userAvatarPreference.collectAsState()
    val effectiveUserName = remember(localUserName, authState) {
        UserAvatarResolver.resolveDisplayName(localUserName, authState)
    }

    val layoutTransitionProgress = remember { Animatable(1f) }
    var lastObservedLayout by remember { mutableStateOf(layoutMode) }
    LaunchedEffect(layoutMode) {
        if (lastObservedLayout != layoutMode) {
            lastObservedLayout = layoutMode
            if (!reduceAnimations) {
                layoutTransitionProgress.snapTo(0.84f)
                layoutTransitionProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                )
            } else {
                layoutTransitionProgress.snapTo(1f)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("mobile_favorites_screen")
    ) {
        // Persistent Favorites Header with synchronized List/Grid layout switch & Google profile avatar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Favorites",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    color = palette.primaryText
                )
                Text(
                    text = "${favoriteStations.size} saved ${if (favoriteStations.size == 1) "station" else "stations"}",
                    fontSize = 12.5.sp,
                    color = palette.secondaryText
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.toggleMobileStationsLayoutMode()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mobile_favorites_layout_toggle")
                ) {
                    AnimatedContent(
                        targetState = layoutMode,
                        transitionSpec = {
                            fadeIn(tween(if (reduceAnimations) 0 else 160))
                                .togetherWith(fadeOut(tween(if (reduceAnimations) 0 else 120)))
                        },
                        label = "favorites_layout_toggle_icon"
                    ) { mode ->
                        Icon(
                            imageVector = if (mode == MobileStationsLayoutMode.LIST) {
                                Icons.Outlined.GridView
                            } else {
                                Icons.AutoMirrored.Outlined.ViewList
                            },
                            contentDescription = if (mode == MobileStationsLayoutMode.LIST) {
                                "Switch to grid view"
                            } else {
                                "Switch to list view"
                            },
                            tint = palette.primaryText,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onOpenProfile)
                        .semantics { contentDescription = "Open profile and settings" },
                    contentAlignment = Alignment.Center
                ) {
                    MobileUserAvatarCircle(
                        userName = effectiveUserName,
                        userAvatarSeed = userAvatarSeed,
                        authState = authState,
                        avatarPreference = avatarPreference,
                        sizeDp = 36
                    )
                }
            }
        }

        val transitionMs = if (reduceAnimations) 0 else 240
        AnimatedContent(
            targetState = favoriteStations.isEmpty(),
            transitionSpec = {
                fadeIn(tween(transitionMs, easing = FastOutSlowInEasing))
                    .togetherWith(fadeOut(tween(transitionMs / 2)))
            },
            modifier = Modifier.weight(1f),
            label = "favorites_empty_to_list_transition"
        ) { isEmpty ->
            if (isEmpty) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedFavoritesEmptyState(
                        isVisible = isScreenVisible,
                        reduceAnimations = reduceAnimations,
                        onExploreStations = onNavigateToExplore
                    )
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val gridColumns = MobileStationsLayoutPolicy.computeGridColumns(maxWidth.value.toInt())
                    val gridRows = remember(favoriteStations, gridColumns, layoutMode) {
                        if (layoutMode == MobileStationsLayoutMode.GRID) {
                            favoriteStations.chunked(gridColumns)
                        } else {
                            emptyList()
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(
                            if (layoutMode == MobileStationsLayoutMode.GRID) 10.dp else 8.dp
                        )
                    ) {
                        if (layoutMode == MobileStationsLayoutMode.LIST) {
                            items(favoriteStations, key = { "fav_list_${it.id}" }) { station ->
                                val isCurrent = currentStation?.id == station.id
                                MobileStationRow(
                                    station = station,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && isPlaying,
                                    isLoading = isCurrent && isLoading,
                                    viewModel = viewModel,
                                    onPlayClick = {
                                        if (isCurrent) viewModel.togglePlayPause() else viewModel.playStation(station)
                                    },
                                    onRowClick = {
                                        if (isCurrent) {
                                            if (canExpandNowPlaying) onExpandNowPlaying() else viewModel.togglePlayPause()
                                        } else {
                                            viewModel.playStation(station)
                                        }
                                    },
                                    onLongPressDetails = { onInspectStation(station) },
                                    showRemoveFavorite = true,
                                    onRemoveFavorite = { viewModel.toggleFavorite(station.id) },
                                    reduceAnimations = reduceAnimations,
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp)
                                        .graphicsLayer {
                                            alpha = layoutTransitionProgress.value
                                        }
                                )
                            }
                        } else {
                            items(gridRows, key = { row -> "fav_grid_${row.first().id}" }) { rowStations ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .graphicsLayer {
                                            alpha = layoutTransitionProgress.value
                                            val s = 0.97f + 0.03f * layoutTransitionProgress.value
                                            scaleX = s
                                            scaleY = s
                                        },
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowStations.forEach { station ->
                                        val isCurrent = currentStation?.id == station.id
                                        MobileStationGridCard(
                                            station = station,
                                            isCurrent = isCurrent,
                                            isPlaying = isCurrent && isPlaying,
                                            isLoading = isCurrent && isLoading,
                                            viewModel = viewModel,
                                            onPlayClick = {
                                                if (isCurrent) viewModel.togglePlayPause() else viewModel.playStation(station)
                                            },
                                            onCardClick = {
                                                if (isCurrent) {
                                                    if (canExpandNowPlaying) onExpandNowPlaying() else viewModel.togglePlayPause()
                                                } else {
                                                    viewModel.playStation(station)
                                                }
                                            },
                                            onLongPressDetails = { onInspectStation(station) },
                                            showRemoveFavorite = true,
                                            onRemoveFavorite = { viewModel.toggleFavorite(station.id) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(gridColumns - rowStations.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact playback strip rendered ONLY on Explore & Favorites tabs (NEVER on Home)
 * so playback remains controllable during secondary tab browsing without duplicating Home's player.
 */
@Composable
private fun MobileCompactBottomPlayerStrip(
    station: Station,
    isPlaying: Boolean,
    isLoading: Boolean,
    playbackState: WavePlaybackState,
    viewModel: MainViewModel,
    onPlayPause: () -> Unit,
    onRetry: () -> Unit,
    onOpenHomePlayer: () -> Unit
) {
    val palette = LocalMobilePalette.current
    val haptic = LocalHapticFeedback.current
    val isFailure = playbackState.isRecoverableFailure

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .clickable(onClick = onOpenHomePlayer)
            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            .testTag("mobile_secondary_player_strip"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StationLogoImage(
            station = station,
            thumbnailSizeDp = 40.dp,
            shape = RoundedCornerShape(10.dp),
            viewModel = viewModel,
            modifier = Modifier.size(40.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = station.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    isFailure -> "Unavailable"
                    isLoading -> "Connecting"
                    isPlaying -> "LIVE"
                    else -> "Paused"
                },
                fontSize = 11.5.sp,
                color = if (isFailure) palette.errorText else palette.secondaryText,
                maxLines = 1
            )
        }
        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (isFailure) onRetry() else onPlayPause()
            },
            modifier = Modifier.size(48.dp)
        ) {
            when {
                isLoading -> CircularProgressIndicator(
                    color = palette.primaryAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                isFailure -> Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Retry stream",
                    tint = palette.primaryAccent
                )
                isPlaying -> Icon(
                    imageVector = Icons.Default.Pause,
                    contentDescription = "Pause",
                    tint = palette.primaryAccent
                )
                else -> Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play",
                    tint = palette.primaryAccent
                )
            }
        }
    }
}

/**
 * Backwards-compatible wrapper delegating to the Premium Wave Motion 3-Tab Bottom Navigation Bar.
 */
@Composable
fun MobileBottomNavBar(
    activeTab: MobileNavTab,
    showLabels: Boolean = false,
    reduceAnimations: Boolean = false,
    onSelectTab: (MobileNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    MobileWaveMotionBottomNavBar(
        activeTab = activeTab,
        showLabels = showLabels,
        isBarVisible = true,
        reduceAnimations = reduceAnimations,
        onSelectTab = onSelectTab,
        modifier = modifier
    )
}

/**
 * Compact horizontal "Suggested for you" carousel displayed strictly between the
 * Intelligent Home Banner and "Browse Stations" on mobile (<= 767dp).
 * Artwork reduced ~13% (76dp) for clean proportions, borderless cards, 16dp horizontal edge padding.
 */
@Composable
private fun MobileSuggestedForYouSection(
    stations: List<Station>,
    currentStationId: Int?,
    isPlaying: Boolean,
    viewModel: MainViewModel,
    onStationClick: (Station) -> Unit
) {
    val palette = LocalMobilePalette.current
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag("mobile_suggested_for_you_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Suggested for you",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            color = palette.primaryText,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .testTag("mobile_suggested_for_you_title")
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mobile_suggested_for_you_row")
        ) {
            items(stations, key = { "suggested_${it.id}" }) { station ->
                val isCurrent = currentStationId == station.id
                val isActivePlaying = isCurrent && isPlaying
                val metadataSubtitle = remember(station.id, station.category, station.language, station.isDynamicAir) {
                    StationMetadataFormatter.formatCategoryLanguage(station)
                }

                Column(
                    modifier = Modifier
                        .width(86.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(
                            role = Role.Button,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onStationClick(station)
                            }
                        )
                        .semantics {
                            contentDescription = "Suggested station ${station.name}"
                        }
                        .padding(vertical = 2.dp)
                        .testTag("suggested_station_card_${station.id}"),
                    horizontalAlignment = Alignment.Start
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        StationLogoImage(
                            station = station,
                            thumbnailSizeDp = 76.dp,
                            shape = RoundedCornerShape(14.dp),
                            viewModel = viewModel,
                            modifier = Modifier.size(76.dp)
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(5.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCurrent) palette.primaryAccent
                                    else palette.surface.copy(alpha = 0.92f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isActivePlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = if (isCurrent) palette.onAccent else palette.primaryText,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = station.name,
                        fontSize = 12.sp,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isCurrent) palette.primaryAccent else palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (metadataSubtitle.isNotEmpty()) {
                        Text(
                            text = metadataSubtitle,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Normal,
                            color = palette.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("suggested_station_meta_${station.id}")
                        )
                    }
                }
            }
        }
    }
}

