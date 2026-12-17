package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.playback.PlaybackMode
import com.example.playback.PlaybackService
import com.example.ui.*
import com.example.ui.mobile.MobileLayoutBreakpoints
import com.example.ui.mobile.MobileWaveRadioShell
import com.example.ui.theme.CyberTheme
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private var mainViewModel: MainViewModel? = null
    private val pendingOpenRoute = MutableStateFlow<String?>(null)

    override fun onStart() {
        super.onStart()
        mainViewModel?.syncPlaybackState()
        mainViewModel?.onAppForegrounded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractOpenScreen(intent)?.let { route ->
            pendingOpenRoute.value = route
        }
    }

    private fun extractOpenScreen(intent: Intent?): String? {
        val target = intent?.getStringExtra(PlaybackService.EXTRA_OPEN_SCREEN)
        return when (target) {
            "player" -> "player"
            "stations" -> "stations"
            "favorites" -> "favorites"
            "settings" -> "settings"
            else -> null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Exit mandatory Android 12+ system splash immediately on frame 0 with zero exit animation delay
        // so the app flows seamlessly into the user's selected startup animation (or directly into Home).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }
        enableEdgeToEdge()

        val shouldShowInitialSplash = AppSessionManager.shouldShowSplash(savedInstanceState)
        StartupPerformanceTracker.markActivityCreate(isWarmStart = !shouldShowInitialSplash)

        extractOpenScreen(intent)?.let { route ->
            pendingOpenRoute.value = route
        }

        // Reuse process-wide singleton repository (already warming off-main-thread since WaveRadioApp.onCreate)
        val repository = (application as WaveRadioApp).stationRepository
        val viewModel = ViewModelProvider(
            this,
            MainViewModelFactory(applicationContext, repository)
        )[MainViewModel::class.java]
        this.mainViewModel = viewModel

        setContent {
            val fontScale by viewModel.fontSizeScale.collectAsState()
            val currentDensity = androidx.compose.ui.platform.LocalDensity.current
            val customDensity = androidx.compose.ui.unit.Density(
                density = currentDensity.density,
                fontScale = (currentDensity.fontScale * fontScale).coerceIn(0.85f, 1.85f)
            )

            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides customDensity) {
                MyApplicationTheme(darkTheme = true, dynamicColor = false) {
                    val hasSeenSplash by viewModel.hasSeenSplash.collectAsState()
                    val startupMode by viewModel.startupAnimationMode.collectAsState()
                    val isEssentialStartupReady by viewModel.isEssentialStartupReady.collectAsState()
                    val playbackPrefs by viewModel.playbackPreferences.collectAsState()
                    val accentId by viewModel.accentColorId.collectAsState()
                    val qualityTier = rememberAnimationQualityTier(userReduceMotion = playbackPrefs.reduceAnimations)
                    var splashDismissedInSession by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                    val pendingRoute by pendingOpenRoute.collectAsState()

                    // Instantiate ONLY when cold-start + user selected Classic or Wave Motion + no deep link
                    val showSplash = StartupAnimationPolicy.shouldDisplayStartupOverlay(
                        mode = startupMode,
                        isColdProcessLaunch = shouldShowInitialSplash,
                        hasSeenSplashInSession = hasSeenSplash || splashDismissedInSession,
                        hasPendingDeepLink = pendingRoute != null
                    )

                    // Mark splash seen immediately when mode is NONE so warm restarts never re-check
                    LaunchedEffect(startupMode, shouldShowInitialSplash) {
                        if (startupMode == StartupAnimationMode.NONE && shouldShowInitialSplash && !hasSeenSplash) {
                            splashDismissedInSession = true
                            viewModel.markSplashSeen()
                        }
                    }

                    // Once Home is visible & essential local data is ready, record real startup completion
                    // and trigger deferred Priority 2 background services (Firestore sync, Media3, stale AIR refresh).
                    LaunchedEffect(showSplash, isEssentialStartupReady) {
                        if (!showSplash && isEssentialStartupReady) {
                            StartupPerformanceTracker.markHomeInteractive(startupMode.id)
                            viewModel.onHomeInteractive()
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        MainAppScreen(
                            viewModel = viewModel,
                            pendingRoute = pendingRoute,
                            isStartupOverlayVisible = showSplash,
                            isEssentialStartupReady = isEssentialStartupReady,
                            onPendingRouteConsumed = { pendingOpenRoute.value = null }
                        )
                        if (showSplash) {
                            WaveRadioStartupOverlay(
                                mode = startupMode,
                                accentColor = com.example.ui.mobile.MobileWavePalettes.mobileAccentSwatches
                                    .firstOrNull { (id, _, _) ->
                                        val norm = accentId.trim().lowercase()
                                        id == norm || (id == "lavender" && norm == "purple") || (id == "coral" && norm == "orange")
                                    }?.third ?: CyberTheme.getAccentColor(accentId),
                                isEssentialDataReady = isEssentialStartupReady,
                                qualityTier = qualityTier,
                                isPreview = false,
                                onComplete = {
                                    splashDismissedInSession = true
                                    viewModel.markSplashSeen()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MainAppScreen(
    viewModel: MainViewModel,
    pendingRoute: String? = null,
    isStartupOverlayVisible: Boolean = false,
    isEssentialStartupReady: Boolean = true,
    onPendingRouteConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val launcher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { _ -> }

        // Defer runtime notification permission request until Home is visible & interactive
        LaunchedEffect(isStartupOverlayVisible, isEssentialStartupReady) {
            if (!isStartupOverlayVisible && isEssentialStartupReady &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var showWebsiteChooser by remember { mutableStateOf(false) }
    val websiteOpenMode by viewModel.websiteOpenMode.collectAsState()
    val accentColor = CyberTheme.getAccentColor(viewModel.accentColorId.collectAsState().value)

    val handleOpenWebsite: () -> Unit = {
        when (websiteOpenMode) {
            WebsiteOpenMode.CHROME -> {
                WebsiteLauncher.openInChrome(context)
            }
            WebsiteOpenMode.OTHER_BROWSER -> {
                WebsiteLauncher.openInChooser(context)
            }
            WebsiteOpenMode.ASK_EVERY_TIME -> {
                showWebsiteChooser = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isMobileViewport = MobileLayoutBreakpoints.isMobileWidth(maxWidth.value.toInt())
        if (isMobileViewport) {
            MobileWaveRadioShell(
                viewModel = viewModel,
                pendingRoute = pendingRoute,
                isStartupOverlayVisible = isStartupOverlayVisible,
                onPendingRouteConsumed = onPendingRouteConsumed,
                onOpenWebsite = handleOpenWebsite
            )
            if (showWebsiteChooser) {
                OpenWebsiteChooserDialog(
                    onDismiss = { showWebsiteChooser = false },
                    onChooseChrome = {
                        showWebsiteChooser = false
                        WebsiteLauncher.openInChrome(context)
                    },
                    onChooseOther = {
                        showWebsiteChooser = false
                        WebsiteLauncher.openInChooser(context)
                    },
                    accentColor = accentColor
                )
            }
            return@BoxWithConstraints
        }

        // Desktop / Tablet interface (768dp and above) — preserved completely untouched
        DesktopPreservedAppScreen(
            viewModel = viewModel,
            pendingRoute = pendingRoute,
            onPendingRouteConsumed = onPendingRouteConsumed,
            handleOpenWebsite = handleOpenWebsite,
            showWebsiteChooser = showWebsiteChooser,
            onDismissWebsiteChooser = { showWebsiteChooser = false },
            accentColor = accentColor
        )
    }
}

@Composable
private fun DesktopPreservedAppScreen(
    viewModel: MainViewModel,
    pendingRoute: String? = null,
    onPendingRouteConsumed: () -> Unit = {},
    handleOpenWebsite: () -> Unit,
    showWebsiteChooser: Boolean,
    onDismissWebsiteChooser: () -> Unit,
    accentColor: Color
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "home"

    val navigateToTab: (String) -> Unit = { targetRoute ->
        if (currentRoute != targetRoute) {
            navController.navigate(targetRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // Open full Wave Player (or target route) reliably when user taps Android Media Notification
    LaunchedEffect(pendingRoute) {
        val target = pendingRoute ?: return@LaunchedEffect
        if (target == "settings") {
            if (currentRoute != "settings") {
                navController.navigate("settings") { launchSingleTop = true }
            }
        } else {
            navigateToTab(target)
        }
        onPendingRouteConsumed()
    }

    // Handle system back button and gesture navigation across all Android smartphones
    BackHandler(enabled = currentRoute != "home") {
        if (currentRoute == "settings") {
            navController.popBackStack()
        } else {
            navigateToTab("home")
        }
    }

    val glassStyle by viewModel.glassStyle.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val playbackPreferences by viewModel.playbackPreferences.collectAsState()
    val currentStation by viewModel.currentStation.collectAsState()
    val userAvatarSeed by viewModel.userAvatarSeed.collectAsState()
    val playbackMode by viewModel.playbackMode.collectAsState()
    val webMetadata by viewModel.webMetadata.collectAsState()
    val isWebActive by viewModel.isWebPlaybackActive.collectAsState()

    val isAnyPlaying = if (playbackMode == PlaybackMode.WEB) webMetadata.isPlaying else isPlaying

    var viewStyle by remember { mutableStateOf("list") } // "list" or "grid" for stations screen

    Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = CyberTheme.AppBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                val gradientOffset = if (playbackPreferences.reduceAnimations) {
                    0f
                } else {
                    val infiniteTransition = rememberInfiniteTransition(label = "player_gradient")
                    infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1000f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 3000, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "gradient_offset"
                    ).value
                }

                val movingGradient = Brush.linearGradient(
                    colors = listOf(
                        CyberTheme.WaveOrange,
                        CyberTheme.WavePink,
                        CyberTheme.WavePurple,
                        CyberTheme.WaveBlue,
                        CyberTheme.WaveOrange
                    ),
                    start = Offset(gradientOffset, 0f),
                    end = Offset(gradientOffset + 300f, 300f),
                    tileMode = TileMode.Repeated
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CyberTheme.getGlassBackground(glassStyle)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        NavigationBar(
                            containerColor = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp),
                            windowInsets = WindowInsets(0, 0, 0, 0)
                        ) {
                        val items = listOf(
                            Triple("home", Icons.Default.Home, "Home"),
                            Triple("stations", Icons.Default.Radio, "Stations"),
                            Triple("player", Icons.Default.PlayCircle, "Player"),
                            Triple("favorites", Icons.Default.Favorite, "Favorites"),
                            Triple("profile", Icons.Default.Person, "Profile")
                        )

                        val profileAvatarUrl = getAvatarUrlForSeed(userAvatarSeed, size = 96)

                        items.forEach { (route, icon, label) ->
                            val isSelected = currentRoute == route || (route == "profile" && currentRoute == "settings")
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { navigateToTab(route) },
                            icon = {
                                if (route == "player") {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(movingGradient)
                                            .padding(if (isSelected) 0.dp else 2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) Color.Transparent
                                                    else Color(0xEE0B0D1B)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isAnyPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
                                                contentDescription = label,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                } else if (route == "profile") {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) accentColor.copy(alpha = 0.25f) else Color(0x15FFFFFF))
                                            .border(
                                                width = if (isSelected) 1.5.dp else 0.5.dp,
                                                color = if (isSelected) accentColor else Color(0x33FFFFFF),
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(LocalContext.current)
                                                .data(profileAvatarUrl)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = label,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = if (isSelected) CyberTheme.WaveOrange else CyberTheme.TextMuted
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = if (route == "player") FontWeight.ExtraBold else FontWeight.Bold,
                                    color = if (route == "player") {
                                        if (isSelected) CyberTheme.WaveOrange else Color.White
                                    } else if (isSelected) CyberTheme.WaveOrange else CyberTheme.TextMuted
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = if (route == "player") Color.Transparent else CyberTheme.WaveOrange.copy(alpha = 0.18f)
                            )
                        )
                    }
                }
            }
        }
    }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CyberTheme.AppBackground)
                .clipToBounds(),
            contentAlignment = Alignment.TopCenter
        ) {
            // Screen Routing - Adaptive width constraint for all smartphones, foldables and tablets
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .clipToBounds()
            ) {
                composable("home") {
                    HomeScreen(
                        viewModel = viewModel,
                        onNavigateToPlayer = { navigateToTab("player") },
                        onNavigateToStations = { navigateToTab("stations") },
                        onOpenWebsite = handleOpenWebsite
                    )
                }
                composable("stations") {
                    StationsScreen(
                        viewModel = viewModel,
                        viewStyle = viewStyle,
                        onViewStyleToggle = { viewStyle = if (viewStyle == "list") "grid" else "list" },
                        onBackToHome = { navigateToTab("home") }
                    )
                }
                composable("favorites") {
                    FavoritesScreen(
                        viewModel = viewModel,
                        onNavigateToStations = { navigateToTab("stations") }
                    )
                }
                composable("profile") {
                    ProfileScreen(
                        viewModel = viewModel,
                        onOpenWebsite = handleOpenWebsite,
                        onNavigateToSettings = { navController.navigate("settings") }
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenWebsite = handleOpenWebsite
                    )
                }
                composable("player") {
                    PlayerScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onNavigateToStations = { navigateToTab("stations") }
                    )
                }
                composable("website") {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }

            // Persistent Floating Mini-Player Card across all browsing views (Home, Stations, Favorites, Profile)
            // Hidden only on Full Player and Settings screens; never disappears on stream failures.
            val isWebModeActive = playbackMode == PlaybackMode.WEB && (isWebActive || webMetadata.isPlaying)
            val showMiniPlayer = currentRoute != "player" &&
                currentRoute != "settings" &&
                (currentStation != null || isWebModeActive)
            if (showMiniPlayer) {
                val bottomOffset = innerPadding.calculateBottomPadding()
                val isCurrentActivePlaying = if (isWebModeActive) webMetadata.isPlaying else isPlaying

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = bottomOffset + 6.dp, start = 12.dp, end = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CompactGlassMediaPlayerCard(
                        station = currentStation,
                        isPlaying = isCurrentActivePlaying,
                        isLoading = isLoading,
                        playbackState = playbackState,
                        onPlayPause = { viewModel.togglePlayPause() },
                        onRetry = { viewModel.retryCurrentStation() },
                        onPrev = { viewModel.prevStation() },
                        onNext = { viewModel.nextStation() },
                        onClickCard = { navigateToTab("player") },
                        reduceAnimations = playbackPreferences.reduceAnimations,
                        webMetadataTitle = webMetadata.title,
                        webMetadataArtist = webMetadata.artist,
                        webMetadataArtwork = webMetadata.artworkUrl,
                        isWebMode = isWebModeActive
                    )
                }
            }

            // Wave Radio Website Chooser Dialog
            if (showWebsiteChooser) {
                OpenWebsiteChooserDialog(
                    onDismiss = onDismissWebsiteChooser,
                    onChooseChrome = {
                        onDismissWebsiteChooser()
                        WebsiteLauncher.openInChrome(context)
                    },
                    onChooseOther = {
                        onDismissWebsiteChooser()
                        WebsiteLauncher.openInChooser(context)
                    },
                    accentColor = accentColor
                )
            }
        }
    }
}
