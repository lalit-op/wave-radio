package com.example

import android.Manifest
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
import com.example.data.StationRepository
import com.example.data.WaveCastDatabase
import com.example.playback.PlaybackMode
import com.example.ui.*
import com.example.ui.theme.CyberTheme
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private var mainViewModel: MainViewModel? = null

    override fun onResume() {
        super.onResume()
        mainViewModel?.syncPlaybackState()
    }

    override fun onStart() {
        super.onStart()
        mainViewModel?.syncPlaybackState()
        mainViewModel?.onAppForegrounded()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Core singletons init
        val database = WaveCastDatabase.getDatabase(applicationContext)
        val repository = StationRepository(applicationContext, database.stationDao())
        val viewModel = ViewModelProvider(
            this,
            MainViewModelFactory(applicationContext, repository)
        )[MainViewModel::class.java]
        this.mainViewModel = viewModel

        val shouldShowInitialSplash = AppSessionManager.shouldShowSplash(savedInstanceState)

        setContent {
            val fontScale by viewModel.fontSizeScale.collectAsState()
            val currentDensity = androidx.compose.ui.platform.LocalDensity.current
            val customDensity = androidx.compose.ui.unit.Density(
                density = currentDensity.density,
                fontScale = fontScale
            )

            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides customDensity) {
                MyApplicationTheme(darkTheme = true, dynamicColor = false) {
                    val hasSeenSplash by viewModel.hasSeenSplash.collectAsState()
                    var splashDismissedInSession by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                    val showSplash = shouldShowInitialSplash && !hasSeenSplash && !splashDismissedInSession

                    Box(modifier = Modifier.fillMaxSize()) {
                        MainAppScreen(viewModel)
                        if (showSplash) {
                            SplashScreen(onNavigateToMain = {
                                splashDismissedInSession = true
                                viewModel.markSplashSeen()
                            })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MainAppScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val launcher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { _ -> }

        LaunchedEffect(Unit) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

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

    // Handle system back button and gesture navigation across all Android smartphones
    BackHandler(enabled = currentRoute != "home") {
        if (currentRoute == "settings") {
            navController.popBackStack()
        } else {
            navigateToTab("home")
        }
    }

    val accentColor = CyberTheme.getAccentColor(viewModel.accentColorId.collectAsState().value)
    val glassStyle by viewModel.glassStyle.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val currentStation by viewModel.currentStation.collectAsState()
    val userAvatarSeed by viewModel.userAvatarSeed.collectAsState()
    val playbackMode by viewModel.playbackMode.collectAsState()
    val webMetadata by viewModel.webMetadata.collectAsState()
    val isWebActive by viewModel.isWebPlaybackActive.collectAsState()

    val isAnyPlaying = if (playbackMode == PlaybackMode.WEB) webMetadata.isPlaying else isPlaying

    var viewStyle by remember { mutableStateOf("list") } // "list" or "grid" for stations screen
    var showWebsiteChooser by remember { mutableStateOf(false) }
    val websiteOpenMode by viewModel.websiteOpenMode.collectAsState()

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

    Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = CyberTheme.AppBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                val infiniteTransition = rememberInfiniteTransition(label = "player_gradient")
                val gradientOffset by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1000f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 3000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "gradient_offset"
                )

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

            // Floating In-App Glassmorphism Media Player Card
            // Shown across browsing views (stations, favorites, profile) when a channel is selected
            // Hidden on "home" (where the integrated Now Playing panel is displayed) and "player"
            val isWebModeActive = playbackMode == PlaybackMode.WEB && (isWebActive || webMetadata.isPlaying)
            if (currentRoute != "player" && currentRoute != "home" && (currentStation != null || isWebModeActive)) {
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
                        onPlayPause = { viewModel.togglePlayPause() },
                        onPrev = { viewModel.prevStation() },
                        onNext = { viewModel.nextStation() },
                        onClickCard = { navigateToTab("player") },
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
        }
    }
}
