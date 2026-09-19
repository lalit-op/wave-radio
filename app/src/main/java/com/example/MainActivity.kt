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

        setContent {
            val fontScale by viewModel.fontSizeScale.collectAsState()
            val currentDensity = androidx.compose.ui.platform.LocalDensity.current
            val customDensity = androidx.compose.ui.unit.Density(
                density = currentDensity.density,
                fontScale = fontScale
            )

            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides customDensity) {
                MyApplicationTheme(darkTheme = true, dynamicColor = false) {
                    var showSplash by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
                    Box(modifier = Modifier.fillMaxSize()) {
                        MainAppScreen(viewModel)
                        if (showSplash) {
                            SplashScreen(onNavigateToMain = { showSplash = false })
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
                        Color(0xFFFF007F), // Neon Pink
                        Color(0xFF00F0FF), // Cyber Cyan
                        Color(0xFF7000FF), // Neon Purple
                        Color(0xFFFFD700), // Cyber Gold
                        Color(0xFFFF007F)  // Seamless pink repeat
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
                                        tint = if (isSelected) accentColor else CyberTheme.TextMuted
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = if (route == "player") FontWeight.ExtraBold else FontWeight.Bold,
                                    color = if (route == "player") {
                                        if (isSelected) accentColor else Color.White
                                    } else if (isSelected) accentColor else CyberTheme.TextMuted
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = if (route == "player") Color.Transparent else accentColor.copy(alpha = 0.15f)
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
                .background(CyberTheme.AppBackground),
            contentAlignment = Alignment.TopCenter
        ) {
            // Screen Routing - Adaptive width constraint for all smartphones, foldables and tablets
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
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

            // Floating Mini Player overlay
            // Shown on all views except home and full player
            val isWebModeActive = playbackMode == PlaybackMode.WEB && (isWebActive || webMetadata.isPlaying)
            if (currentRoute != "player" && currentRoute != "home" && (currentStation != null || isWebModeActive)) {
                val bottomOffset = innerPadding.calculateBottomPadding()
                val displayName = if (isWebModeActive) webMetadata.title else currentStation?.name ?: ""
                val displayCategory = if (isWebModeActive) "Web Stream • ${webMetadata.artist}" else currentStation?.category ?: ""
                val displayImage = if (isWebModeActive) {
                    webMetadata.artworkUrl.ifBlank { "https://lalit-op.github.io/harshu/radio/logo.png" }
                } else {
                    currentStation?.logo ?: ""
                }
                val isCurrentActivePlaying = if (isWebModeActive) webMetadata.isPlaying else isPlaying

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = bottomOffset + 6.dp, start = 12.dp, end = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .height(64.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(CyberTheme.getGlassBackground(glassStyle))
                            .clickable {
                                navigateToTab("player")
                            }
                    ) {
                        // Animated seekbar progress line at top of mini player
                        if (isCurrentActivePlaying) {
                            val miniInfinite = rememberInfiniteTransition(label = "mini_player_seekbar")
                            val miniLaserOffset by miniInfinite.animateFloat(
                                initialValue = 0f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(2200, easing = LinearEasing),
                                    repeatMode = RepeatMode.Restart
                                ),
                                label = "miniLaserOffset"
                            )
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .align(Alignment.TopCenter)
                            ) {
                                val w = size.width
                                val sweepX = miniLaserOffset * (w + 240f) - 120f
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            accentColor.copy(alpha = 0.2f),
                                            accentColor,
                                            Color(0xFF00E5FF),
                                            Color.White,
                                            accentColor.copy(alpha = 0.2f)
                                        ),
                                        startX = sweepX - 120f,
                                        endX = sweepX + 120f
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(displayImage)
                                .crossfade(true)
                                .build(),
                            contentDescription = displayName,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = displayCategory,
                                fontSize = 11.sp,
                                color = if (isWebModeActive) accentColor else CyberTheme.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { viewModel.togglePlayPause() },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        ) {
                            if (isLoading && !isWebModeActive) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (isCurrentActivePlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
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
