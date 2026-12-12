package com.example.ui

import android.content.Intent
import android.widget.Toast
import coil.ImageLoader
import coil.decode.SvgDecoder
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlinx.coroutines.isActive
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.Station
import com.example.data.StreamStatus
import com.example.ui.theme.CyberTheme
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.cos
import kotlin.math.sin

// ============================================================
//  M3 COMPONENT COMPLIANCE: MODIFIERS AND GLASS
// ============================================================
@Composable
fun Modifier.glassPanel(style: String, accentId: String): Modifier {
    val bg = CyberTheme.getGlassBackground(style)
    val border = CyberTheme.getGlassBorderColor(style, accentId)
    return this.drawBehind {
        drawRect(color = bg)
    }.border(
        width = 1.dp,
        color = border,
        shape = RoundedCornerShape(16.dp)
    )
}

// ============================================================
//  CLEAN, PREMIUM WAVE RADIO SPLASH SCREEN
// ============================================================
@Composable
fun SplashScreen(onNavigateToMain: () -> Unit) {
    // 0.0 – 0.5 sec: Dark background + subtle ambient atmospheric glow
    val ambientGlowAlpha = remember { Animatable(0f) }

    // 0.5 – 1.5 sec: Wave Radio logo smoothly fades and scales in + subtle glow
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.88f) }
    val logoGlowAlpha = remember { Animatable(0f) }

    // 1.5 – 3.2 sec: Subtle breathing/glow animation (no bouncing)
    val infiniteTransition = rememberInfiniteTransition(label = "splash_infinite")
    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.025f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathing_scale"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    // 3.2 – 4.2 sec: "WAVE RADIO" title
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(18f) }

    // 4.0 – 4.7 sec: "FEEL THE MUSIC. LIVE THE WAVE." tagline
    val taglineAlpha = remember { Animatable(0f) }
    val taglineOffsetY = remember { Animatable(12f) }

    // 4.7 – 5.0 sec: Smooth fade-out of splash screen into Home screen
    val splashOverallAlpha = remember { Animatable(1f) }

    // Sequence trigger (Exact 5.0-second timeline)
    LaunchedEffect(Unit) {
        // 0.0 – 0.5 sec: Dark background appears with ambient glow
        ambientGlowAlpha.animateTo(1f, tween(500, easing = LinearEasing))

        // 0.5 – 1.5 sec: Wave Radio logo smoothly fades and scales in
        coroutineScope {
            launch {
                logoAlpha.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
            }
            launch {
                logoScale.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
            }
            launch {
                logoGlowAlpha.animateTo(0.85f, tween(1000, easing = FastOutSlowInEasing))
            }
        }

        // 1.5 – 3.2 sec: Keep logo centered with subtle breathing/glow (1700ms)
        delay(1700)

        // 3.2 – 4.2 sec: "WAVE RADIO" appears under the logo (starts at 3.2s)
        launch {
            titleAlpha.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
        }
        launch {
            titleOffsetY.animateTo(0f, tween(800, easing = FastOutSlowInEasing))
        }

        // 4.0 – 4.7 sec: Tagline appears (at 4.0s, which is 800ms after 3.2s)
        delay(800)
        launch {
            taglineAlpha.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
        launch {
            taglineOffsetY.animateTo(0f, tween(700, easing = FastOutSlowInEasing))
        }

        // 4.7 – 5.0 sec: Fade out the splash screen smoothly (at 4.7s, which is 700ms after 4.0s)
        delay(700)
        splashOverallAlpha.animateTo(0f, tween(300, easing = LinearEasing))

        // 5.0 sec: Transition to Main Home
        onNavigateToMain()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = splashOverallAlpha.value
            }
            .background(Color(0xFF050711))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                onNavigateToMain()
            },
        contentAlignment = Alignment.Center
    ) {
        // --- 1. SUBTLE BLUE, PURPLE, PINK ATMOSPHERIC GLOW ---
        if (ambientGlowAlpha.value > 0f) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = ambientGlowAlpha.value * glowPulse }
            ) {
                val w = size.width
                val h = size.height

                // Top-left neon pink atmospheric haze
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFF007F).copy(alpha = 0.22f),
                            Color(0xFF7928CA).copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.22f, h * 0.32f),
                        radius = w * 0.65f
                    ),
                    center = Offset(w * 0.22f, h * 0.32f),
                    radius = w * 0.65f
                )

                // Center-right cyan/blue atmospheric haze
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF00E5FF).copy(alpha = 0.20f),
                            Color(0xFF0051FF).copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.78f, h * 0.46f),
                        radius = w * 0.65f
                    ),
                    center = Offset(w * 0.78f, h * 0.46f),
                    radius = w * 0.65f
                )

                // Center deep purple backing glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF8A00FF).copy(alpha = 0.24f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.45f),
                        radius = w * 0.55f
                    ),
                    center = Offset(w * 0.5f, h * 0.45f),
                    radius = w * 0.55f
                )
            }
        }

        // Safe area content container
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            // Subtle "Skip" button in top-right corner
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 20.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x18FFFFFF))
                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
                    .clickable { onNavigateToMain() }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Skip",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
            val logoSize = (maxWidth * 0.46f).coerceIn(160.dp, 210.dp)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                // --- 2. OFFICIAL WAVE RADIO LOGO WITH SOFT NEON GLOW ---
                Box(
                    modifier = Modifier.size(logoSize * 1.5f),
                    contentAlignment = Alignment.Center
                ) {
                    // Soft neon glow around the logo
                    if (logoGlowAlpha.value > 0f) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val effGlow = logoGlowAlpha.value * glowPulse
                            val glowRadius = size.width * 0.45f

                            // Purple / Pink atmospheric radial glow
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF9000FF).copy(alpha = 0.38f * effGlow),
                                        Color(0xFFFF007F).copy(alpha = 0.22f * effGlow),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = glowRadius
                                ),
                                center = center,
                                radius = glowRadius
                            )

                            // Cyan rim glow
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF00E5FF).copy(alpha = 0.25f * effGlow),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = glowRadius * 0.85f
                                ),
                                center = center,
                                radius = glowRadius * 0.85f
                            )
                        }
                    }

                    // Main Official Wave Radio Logo (Exact provided image, uncropped & undistorted)
                    Image(
                        painter = painterResource(id = com.example.R.drawable.ic_wave_app_logo),
                        contentDescription = "Wave Radio Logo",
                        modifier = Modifier
                            .size(logoSize)
                            .graphicsLayer {
                                val currentScale = if (logoScale.value >= 1f) {
                                    breathingScale
                                } else {
                                    logoScale.value
                                }
                                scaleX = currentScale
                                scaleY = currentScale
                                alpha = logoAlpha.value
                            },
                        contentScale = ContentScale.Fit
                    )
                }

                Spacer(modifier = Modifier.height(26.dp))

                // --- 3. TYPOGRAPHY: "WAVE RADIO" ---
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = titleAlpha.value
                            translationY = titleOffsetY.value
                        }
                ) {
                    Text(
                        text = "WAVE",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 4.sp,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    val radioGradient = remember {
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFFFF2A85), // Neon Pink
                                Color(0xFF9D00FF), // Purple
                                Color(0xFF00E5FF)  // Cyan
                            )
                        )
                    }

                    Text(
                        text = "RADIO",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 4.sp,
                        style = TextStyle(brush = radioGradient)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // --- 4. TAGLINE: "FEEL THE MUSIC. LIVE THE WAVE." ---
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = taglineAlpha.value
                            translationY = taglineOffsetY.value
                        }
                ) {
                    // Subtle elegant hairline
                    Box(
                        modifier = Modifier
                            .width(140.dp)
                            .height(1.dp)
                            .background(
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color(0xFF9000FF).copy(alpha = 0.5f),
                                        Color(0xFF00E5FF).copy(alpha = 0.6f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "FEEL THE MUSIC. LIVE THE WAVE.",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 2.8.sp,
                        color = Color(0xFF00E5FF).copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

// ============================================================
//  LIVE CLOCK SUB-COMPONENT (HIGH-TECH GLOWING GRADIENT BOX)
// ============================================================
@Composable
fun LiveClock(accentColor: Color) {
    var timeString by remember { mutableStateOf("00:00:00") }

    LaunchedEffect(Unit) {
        while (true) {
            val date = Date()
            val timeFormatter = SimpleDateFormat("hh:mm:ss", Locale.getDefault())
            timeString = timeFormatter.format(date)
            delay(1000)
        }
    }

    // Continuous shifting gradient animation
    val infiniteTransition = rememberInfiniteTransition(label = "clock_gradient")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )

    val angleRad = (angle * Math.PI / 180.0).toFloat()
    val startOffset = Offset(
        x = (cos(angleRad) * 150f + 150f),
        y = (sin(angleRad) * 150f + 150f)
    )
    val endOffset = Offset(
        x = (cos(angleRad + Math.PI.toFloat()) * 150f + 150f),
        y = (sin(angleRad + Math.PI.toFloat()) * 150f + 150f)
    )

    val continuousGradient = Brush.linearGradient(
        colors = listOf(
            accentColor,
            Color(0xFF00E5FF),
            Color(0xFFFF007F),
            Color(0xFF9000FF),
            Color(0xFFFFB700),
            accentColor
        ),
        start = startOffset,
        end = endOffset
    )

    // Pulsing alpha for the dot indicator
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotAlpha"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        // Shifting Gradient Ambient Backlight Aura
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(18.dp))
                .background(continuousGradient)
                .graphicsLayer { alpha = 0.35f }
        )

        // Glassmorphism Main Time Box Container
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0D0F19))
                .border(width = 2.dp, brush = continuousGradient, shape = RoundedCornerShape(18.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                // Pulsing Live Indicator Dot
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(continuousGradient)
                        .graphicsLayer { alpha = dotAlpha }
                )

                Spacer(modifier = Modifier.width(10.dp))

                // Continuous Shifting Gradient Monospace Time
                Text(
                    text = timeString,
                    fontSize = 26.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier
                        .graphicsLayer(alpha = 0.99f)
                        .drawWithCache {
                            onDrawWithContent {
                                drawContent()
                                drawRect(brush = continuousGradient, blendMode = BlendMode.SrcAtop)
                            }
                        }
                )
            }
        }
    }
}

val STATION_CATEGORIES_LIST = listOf(
    "All Stations",
    "All India Radio",
    "Music",
    "FM Radio",
    "Bollywood",
    "Hindi",
    "Punjabi",
    "English",
    "Regional Radio",
    "Tamil",
    "Telugu",
    "Malayalam",
    "Marathi",
    "Bengali",
    "Gujarati",
    "Kannada",
    "Bhojpuri",
    "North East",
    "Retro Music",
    "Devotional",
    "Classical",
    "Artist Radio",
    "International",
    "News",
    "Community Radio",
    "Favourites",
    "Recently Played"
)

// ============================================================
//  HOME SCREEN
// ============================================================
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToPlayer: () -> Unit,
    onNavigateToStations: () -> Unit,
    onOpenWebsite: () -> Unit = {}
) {
    val context = LocalContext.current
    val accentColor = CyberTheme.getAccentColor(viewModel.accentColorId.collectAsState().value)
    val stationsList by viewModel.stations.collectAsState()
    val currentStation by viewModel.currentStation.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val query by viewModel.searchQuery.collectAsState()
    val filtered by viewModel.filteredStations.collectAsState(initial = emptyList())
    val recentList by viewModel.recentlyPlayedStations.collectAsState(initial = emptyList())

    // Auto-updating local date & time ticker (ticks every second)
    var currentTimeCalendar by remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            currentTimeCalendar = Calendar.getInstance()
            delay(1000L)
        }
    }

    val currentHour = currentTimeCalendar.get(Calendar.HOUR_OF_DAY)
    val timeInfo = remember(currentHour) { getTimeBasedGreetingInfo(currentHour) }
    val formattedDate = remember(currentTimeCalendar) {
        SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(currentTimeCalendar.time)
    }
    val formattedTime = remember(currentTimeCalendar) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(currentTimeCalendar.time)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberTheme.AppBackground)
            .statusBarsPadding()
            .clipToBounds()
            .padding(horizontal = 24.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 128.dp)
    ) {
        // Welcome header
        item {
            val headerInfiniteTransition = rememberInfiniteTransition(label = "wave_header_title_anim")
            val headerGradientOffset by headerInfiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 600f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 8000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "header_gradient_offset"
            )
            val headerTitleBrush = Brush.linearGradient(
                colors = listOf(
                    CyberTheme.WaveOrange,
                    CyberTheme.WavePink,
                    CyberTheme.WavePurple,
                    CyberTheme.WaveBlue,
                    CyberTheme.WaveOrange
                ),
                start = Offset(headerGradientOffset, 0f),
                end = Offset(headerGradientOffset + 320f, 0f),
                tileMode = TileMode.Repeated
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_wave_logo),
                        contentDescription = "Wave Radio Logo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "WAVE RADIO",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    style = androidx.compose.ui.text.TextStyle(brush = headerTitleBrush),
                    letterSpacing = 1.5.sp
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Search bar
        item {
            var searchInput by remember { mutableStateOf("") }
            val focusManager = LocalFocusManager.current
            OutlinedTextField(
                value = searchInput,
                onValueChange = {
                    searchInput = it
                    viewModel.setSearchQuery(it)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_input"),
                placeholder = { Text("Search stations...", color = CyberTheme.TextMuted) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = CyberTheme.WaveOrange) },
                trailingIcon = {
                    if (searchInput.isNotEmpty()) {
                        IconButton(onClick = {
                            searchInput = ""
                            viewModel.setSearchQuery("")
                            focusManager.clearFocus()
                        }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = CyberTheme.TextMuted)
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyberTheme.WaveOrange,
                    unfocusedBorderColor = Color(0x33FFFFFF),
                    focusedContainerColor = CyberTheme.CardBackground,
                    unfocusedContainerColor = CyberTheme.CardBackground,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
        }

        // Search Results List (if searching)
        if (query.isNotEmpty()) {
            item {
                Text(
                    text = "Search Results (${filtered.size})",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
            if (filtered.isEmpty()) {
                item {
                    Text(
                        text = "No stations match your query.",
                        color = CyberTheme.TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp)
                    )
                }
            } else {
                itemsIndexed(
                    items = filtered,
                    key = { _, station -> station.id }
                ) { index, station ->
                    StationItemRow(
                        station = station,
                        isActive = currentStation?.id == station.id,
                        isPlaying = currentStation?.id == station.id && isPlaying,
                        accentColor = accentColor,
                        onPlayClick = { viewModel.playStation(station) },
                        onFavClick = { viewModel.toggleFavorite(station.id) },
                        viewModel = viewModel,
                        showPlayButton = false
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        } else {
            // ============================================================
            // SINGLE SHARED CONTAINER CARD: GREETING <-> NOW PLAYING <-> PAUSED
            // The container preserves exact same dimensions, shape, and footprint (210.dp)
            // with zero vertical layout jump when state transitions occur.
            // ============================================================
            item {
                val displayName = if (userName.isNotBlank() && userName != "User") userName else "HR"
                val fullGreeting = "${timeInfo.greetingHeadline}, $displayName ${timeInfo.emoji}"
                val activeStation = currentStation
                val isCurrentlyPlaying = isPlaying || isLoading
                val isStationActive = activeStation != null

                // Continuous slow subtle border gradient movement during active playback
                val infiniteTransition = rememberInfiniteTransition(label = "shared_card_border")
                val borderPhase by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 5000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "border_phase"
                )

                // LIVE badge subtle scale pulse during active playback
                val livePulseScale by infiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = if (isCurrentlyPlaying) 1.14f else 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "live_pulse"
                )

                // Badge text shifting gradient: Blue -> Cyan -> Green -> Orange -> Pink -> Purple
                val badgeOffset by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 600f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 7000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "badge_gradient_offset"
                )
                val badgeTextBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF2E6BFF), // Blue
                        Color(0xFF00E5FF), // Cyan
                        Color(0xFF00E676), // Green
                        Color(0xFFFF7A00), // Orange
                        Color(0xFFFF2E93), // Pink
                        Color(0xFF9D4EDD), // Purple
                        Color(0xFF2E6BFF)  // Blue loop
                    ),
                    start = Offset(badgeOffset, 0f),
                    end = Offset(badgeOffset + 240f, 0f),
                    tileMode = TileMode.Repeated
                )

                // Artwork subtle edge glow pulse (animated when playing, static & subtle when paused)
                val artworkGlowAlpha by infiniteTransition.animateFloat(
                    initialValue = if (isCurrentlyPlaying) 0.35f else 0.15f,
                    targetValue = if (isCurrentlyPlaying) 0.85f else 0.15f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "artwork_glow"
                )

                // Border colors: Orange -> Red/Pink -> Purple -> Blue/Cyan
                val cardBorderBrush = if (isCurrentlyPlaying) {
                    val colors = listOf(
                        Color(0xFFFF7A00), // Orange
                        Color(0xFFFF2E93), // Red/Pink
                        Color(0xFF9D4EDD), // Purple
                        Color(0xFF00E5FF), // Blue/Cyan
                        Color(0xFFFF7A00)
                    )
                    Brush.sweepGradient(colors = colors)
                } else if (isStationActive) {
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFFFF7A00).copy(alpha = 0.45f),
                            Color(0xFFFF2E93).copy(alpha = 0.40f),
                            Color(0xFF9D4EDD).copy(alpha = 0.35f),
                            Color(0xFF00E5FF).copy(alpha = 0.40f)
                        )
                    )
                } else {
                    Brush.linearGradient(
                        listOf(
                            Color(0xFFFF7A00).copy(alpha = 0.50f),
                            Color(0xFFFF2E93).copy(alpha = 0.45f),
                            Color(0xFF9D4EDD).copy(alpha = 0.40f),
                            Color(0xFF00E5FF).copy(alpha = 0.45f)
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clipToBounds()
                        .background(CyberTheme.CardBackground)
                        .border(
                            width = 1.dp,
                            brush = cardBorderBrush,
                            shape = RoundedCornerShape(24.dp)
                        )
                        .then(
                            if (isStationActive) {
                                Modifier.clickable { onNavigateToPlayer() }
                            } else Modifier
                        )
                ) {
                    // Time-based atmospheric visual artwork (crossfades smoothly between Morning / Afternoon / Evening / Night)
                    Crossfade(
                        targetState = timeInfo.period,
                        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                        label = "atmosphere_period_crossfade",
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).clipToBounds()
                    ) { targetPeriod ->
                        TimeAtmosphereCanvas(
                            period = targetPeriod,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).clipToBounds()
                        )
                    }

                    // Content layer padded inside the container (18-20dp horizontal padding)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        // Smooth Crossfade between State 1 (Idle Greeting) and State 2/3 (Now Playing/Paused)
                        Crossfade(
                            targetState = isStationActive,
                            animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                            label = "shared_card_crossfade"
                        ) { hasStation ->
                            if (hasStation && activeStation != null) {
                                // ========================================================
                                // STATE 2 & 3: FULL NOW PLAYING / PAUSED CONTENT
                                // ========================================================
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // TOP / MAIN AREA: Station Artwork (Left, 78dp), Station Details, LIVE badge & small waveform (Right)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // LEFT: Rounded-square station artwork with subtle gradient edge lighting
                                        val artworkBorderBrush = if (isCurrentlyPlaying) {
                                            Brush.sweepGradient(
                                                listOf(
                                                    CyberTheme.WaveOrange,
                                                    CyberTheme.WavePink,
                                                    CyberTheme.WavePurple,
                                                    CyberTheme.WaveBlue,
                                                    CyberTheme.WaveOrange
                                                )
                                            )
                                        } else {
                                            Brush.linearGradient(
                                                listOf(
                                                    CyberTheme.WavePink.copy(alpha = 0.40f),
                                                    CyberTheme.WaveBlue.copy(alpha = 0.25f)
                                                )
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .size(78.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(Color(0xFF0D0F18))
                                                .border(
                                                    width = 1.5.dp,
                                                    brush = artworkBorderBrush,
                                                    shape = RoundedCornerShape(18.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(activeStation.logo)
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = activeStation.name,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(14.dp))

                                        // CENTER: Station Name, LIVE badge, Station description, Small animated waveform
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = activeStation.name,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            Spacer(modifier = Modifier.height(3.dp))

                                            // Status badge: LIVE (pulsing crimson/orange) or PAUSED (subtle glass) + Category
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (isCurrentlyPlaying) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(
                                                                Brush.linearGradient(
                                                                    listOf(
                                                                        CyberTheme.WaveOrange.copy(alpha = 0.25f),
                                                                        CyberTheme.WavePink.copy(alpha = 0.25f)
                                                                    )
                                                                )
                                                            )
                                                            .border(
                                                                0.7.dp,
                                                                CyberTheme.WavePink.copy(alpha = 0.65f),
                                                                RoundedCornerShape(8.dp)
                                                            )
                                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(3.5.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .scale(livePulseScale)
                                                                .clip(CircleShape)
                                                                .background(CyberTheme.WaveOrange)
                                                        )
                                                        Text(
                                                            text = if (isLoading) "BUFFERING" else "LIVE",
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = Color.White,
                                                            letterSpacing = 0.5.sp
                                                        )
                                                    }
                                                } else {
                                                    Text(
                                                        text = "PAUSED",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = CyberTheme.TextMuted,
                                                        letterSpacing = 0.5.sp,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(Color(0x22FFFFFF))
                                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }

                                                // Category tag
                                                Text(
                                                    text = activeStation.category,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = CyberTheme.WaveOrange.copy(alpha = 0.95f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(3.dp))

                                            // Station description & location metadata
                                            val stationDesc = when {
                                                activeStation.slogan.isNotBlank() -> activeStation.slogan
                                                activeStation.location.isNotBlank() -> "AIR • ${activeStation.location}"
                                                else -> "National Radio Service"
                                            }
                                            Text(
                                                text = stationDesc,
                                                fontSize = 11.sp,
                                                color = CyberTheme.TextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            Spacer(modifier = Modifier.height(5.dp))

                                            // Small animated waveform
                                            AnimatedAudioWaveform(
                                                isPlaying = isCurrentlyPlaying,
                                                barCount = 18,
                                                maxBarHeight = 12.dp,
                                                barWidth = 2.5.dp,
                                                barSpacing = 3.dp
                                            )
                                        }
                                    }

                                    // BOTTOM: Hexagonal Previous button, Large hexagonal Pause button, Hexagonal Next button
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        HexagonalControlButton(
                                            icon = Icons.Default.SkipPrevious,
                                            contentDescription = "Previous Station",
                                            onClick = { viewModel.prevStation() },
                                            size = 38.dp,
                                            iconSize = 19.dp,
                                            isPrimary = false
                                        )

                                        Spacer(modifier = Modifier.width(24.dp))

                                        HexagonalControlButton(
                                            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (isPlaying) "Pause" else "Play",
                                            onClick = { viewModel.togglePlayPause() },
                                            size = 48.dp,
                                            iconSize = 24.dp,
                                            isPrimary = true,
                                            isLoading = isLoading
                                        )

                                        Spacer(modifier = Modifier.width(24.dp))

                                        HexagonalControlButton(
                                            icon = Icons.Default.SkipNext,
                                            contentDescription = "Next Station",
                                            onClick = { viewModel.nextStation() },
                                            size = 38.dp,
                                            iconSize = 19.dp,
                                            isPrimary = false
                                        )
                                    }
                                }
                            } else {
                                // ========================================================
                                // STATE 1: IDLE GREETING CONTENT (REFERENCE DIMENSIONS)
                                // ========================================================
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // TOP ROW: WAVE RADIO BADGE (LEFT) + DATE & TIME GLASS BOX (RIGHT)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Left: WAVE RADIO pill badge
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(Color(0x38000000))
                                                .border(
                                                    width = 1.dp,
                                                    brush = Brush.linearGradient(
                                                        listOf(
                                                            Color(0xFF2E6BFF).copy(alpha = 0.50f),
                                                            Color(0xFF00E5FF).copy(alpha = 0.45f),
                                                            Color(0xFFFF7A00).copy(alpha = 0.50f),
                                                            Color(0xFFFF2E93).copy(alpha = 0.50f)
                                                        )
                                                    ),
                                                    shape = RoundedCornerShape(20.dp)
                                                )
                                                .padding(horizontal = 16.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = "WAVE RADIO",
                                                fontSize = 19.sp,
                                                fontWeight = FontWeight.Black,
                                                style = androidx.compose.ui.text.TextStyle(brush = badgeTextBrush),
                                                letterSpacing = 1.5.sp
                                            )
                                        }

                                        // Right: Clean premium glass date/time box
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0x38000000))
                                                .border(
                                                    width = 1.dp,
                                                    brush = Brush.linearGradient(
                                                        listOf(
                                                            Color(0xFFFF7A00).copy(alpha = 0.40f),
                                                            Color(0xFFFF2E93).copy(alpha = 0.35f),
                                                            Color(0xFF00E5FF).copy(alpha = 0.40f)
                                                        )
                                                    ),
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .padding(horizontal = 12.dp, vertical = 5.dp)
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.End
                                            ) {
                                                Text(
                                                    text = formattedDate,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color.White.copy(alpha = 0.85f),
                                                    letterSpacing = 0.3.sp
                                                )
                                                Text(
                                                    text = formattedTime,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    letterSpacing = 0.4.sp
                                                )
                                            }
                                        }
                                    }

                                    // MAIN GREETING & SUBTEXT (Sharing exact left alignment with badge)
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        Text(
                                            text = fullGreeting,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Spacer(modifier = Modifier.height(6.dp))

                                        Text(
                                            text = timeInfo.greetingSubtext,
                                            fontSize = 13.sp,
                                            color = CyberTheme.TextMuted,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = timeInfo.greetingMotto,
                                            fontSize = 12.sp,
                                            color = CyberTheme.TextMuted.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // BOTTOM ROW: SYMMETRICAL ANIMATED AUDIO-WAVEFORM & TAGLINE (HORIZONTALLY BALANCED)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        DecorativeMusicBarsTag(
                                            accentColor = CyberTheme.WaveOrange
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
            }

            // Quick Category selector
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Explore Categories",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "${stationsList.size} Stations",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CyberTheme.WaveOrange
                    )
                }
                val categories = STATION_CATEGORIES_LIST
                val activeCat by viewModel.activeCategory.collectAsState()
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(categories) { _, cat ->
                        val isSelected = activeCat == cat ||
                            (cat == "All Stations" && (activeCat == "All" || activeCat == "All Channels" || activeCat == "All Stations"))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) accentColor.copy(alpha = 0.2f) else CyberTheme.CardBackground)
                                .border(
                                    1.dp,
                                    if (isSelected) accentColor else Color(0x0EFFFFFF),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    viewModel.setActiveCategory(cat)
                                    onNavigateToStations()
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("home_category_chip_${cat.lowercase().replace(" ", "_")}")
                        ) {
                            Text(
                                text = cat,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSelected) accentColor else Color.White
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Trending / Recommended list
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Trending Now 🔥",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentColor.copy(alpha = 0.15f))
                            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "Top 8",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }
            }

            val displayList = stationsList.filter { it.isTrending }.take(8).ifEmpty { stationsList.take(8) }

            itemsIndexed(
                items = displayList,
                key = { _, station -> station.id }
            ) { _, station ->
                StationItemRow(
                    station = station,
                    isActive = currentStation?.id == station.id,
                    isPlaying = currentStation?.id == station.id && isPlaying,
                    accentColor = accentColor,
                    onPlayClick = { viewModel.playStation(station) },
                    onFavClick = { viewModel.toggleFavorite(station.id) },
                    viewModel = viewModel,
                    showPlayButton = false
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

// ============================================================
//  STATIONS SCREEN (WITH GRID/LIST TOGGLE)
// ============================================================
@Composable
fun StationsScreen(
    viewModel: MainViewModel,
    viewStyle: String, // "list" or "grid"
    onViewStyleToggle: () -> Unit,
    onBackToHome: () -> Unit = {}
) {
    val context = LocalContext.current
    val accentColor = CyberTheme.getAccentColor(viewModel.accentColorId.collectAsState().value)
    val currentStation by viewModel.currentStation.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val activeCat by viewModel.activeCategory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val focusManager = LocalFocusManager.current

    val filteredList by viewModel.filteredStations.collectAsState(initial = emptyList())
    val syncDiagnostics by viewModel.syncDiagnostics.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberTheme.AppBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onBackToHome,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0x1AFFFFFF))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Home",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "All Stations", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    val totalStationCount = viewModel.stations.collectAsState().value.size
                    val isAllSelected = activeCat == "All" || activeCat == "All Channels" || activeCat == "All Stations"
                    val subtitle = if (searchQuery.isNotEmpty()) {
                        "${filteredList.size} found of $totalStationCount channels"
                    } else if (!isAllSelected) {
                        "${filteredList.size} in $activeCat • $totalStationCount total"
                    } else {
                        "$totalStationCount Channels • ${syncDiagnostics.verifiedWorkingStations} Verified"
                    }
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        viewModel.refreshAkashvaniNow()
                        Toast.makeText(context, "Refreshing live Akashvani stations...", Toast.LENGTH_SHORT).show()
                    },
                    enabled = !syncDiagnostics.isSyncingAir,
                    modifier = Modifier.testTag("stations_refresh_air_button")
                ) {
                    if (syncDiagnostics.isSyncingAir) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = accentColor
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Sync live Akashvani stations",
                            tint = accentColor
                        )
                    }
                }
                IconButton(onClick = onViewStyleToggle) {
                    Icon(
                        imageVector = if (viewStyle == "list") Icons.Default.GridView else Icons.Default.List,
                        contentDescription = "Toggle View mode",
                        tint = Color.White
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.setSearchQuery(it) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("stations_search_bar"),
            placeholder = {
                Text(
                    text = "Search name, language, category, location...",
                    color = CyberTheme.TextMuted,
                    fontSize = 14.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = if (searchQuery.isNotEmpty()) accentColor else CyberTheme.TextMuted
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = Color.White
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(0xFF10121D),
                unfocusedContainerColor = Color(0xFF10121D),
                focusedBorderColor = accentColor,
                unfocusedBorderColor = Color(0x22FFFFFF),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = accentColor
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() })
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Category Tab Row
        val categories = STATION_CATEGORIES_LIST
        val selectedCatIndex = categories.indexOfFirst {
            it == activeCat || (it == "All Stations" && (activeCat == "All" || activeCat == "All Channels" || activeCat == "All Stations"))
        }.coerceAtLeast(0)
        ScrollableTabRow(
            selectedTabIndex = selectedCatIndex,
            edgePadding = 0.dp,
            containerColor = Color.Transparent,
            contentColor = accentColor,
            indicator = { tabPositions ->
                if (selectedCatIndex < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedCatIndex]),
                        color = accentColor
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            categories.forEach { cat ->
                Tab(
                    selected = (activeCat == cat) ||
                        (cat == "All Stations" && (activeCat == "All" || activeCat == "All Channels" || activeCat == "All Stations")),
                    onClick = { viewModel.setActiveCategory(cat) },
                    text = { Text(text = cat, fontWeight = FontWeight.Bold) },
                    selectedContentColor = accentColor,
                    unselectedContentColor = CyberTheme.TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Station Listing (either in LazyColumn or LazyVerticalGrid)
        if (filteredList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "No stations found", color = CyberTheme.TextMuted)
            }
        } else {
            if (viewStyle == "list") {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 120.dp)
                ) {
                    itemsIndexed(
                        items = filteredList,
                        key = { _, station -> station.id }
                    ) { _, station ->
                        StationItemRow(
                            station = station,
                            isActive = currentStation?.id == station.id,
                            isPlaying = currentStation?.id == station.id && isPlaying,
                            accentColor = accentColor,
                            onPlayClick = { viewModel.playStation(station) },
                            onFavClick = { viewModel.toggleFavorite(station.id) },
                            viewModel = viewModel
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 150.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(
                        items = filteredList,
                        key = { _, station -> station.id }
                    ) { _, station ->
                        StationGridItem(
                            station = station,
                            isActive = currentStation?.id == station.id,
                            isPlaying = currentStation?.id == station.id && isPlaying,
                            accentColor = accentColor,
                            onPlayClick = { viewModel.playStation(station) },
                            onFavClick = { viewModel.toggleFavorite(station.id) },
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }
}

// ============================================================
//  BLUE & YELLOW GRADIENT FAVORITE HELPERS & ANIMATIONS
// ============================================================
@Composable
fun getAnimatedBlueYellowGradient(): Brush {
    val infiniteTransition = rememberInfiniteTransition(label = "blue_yellow_shift")
    val offsetAnim by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 600f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shift"
    )
    return Brush.linearGradient(
        colors = listOf(
            Color(0xFF0072FF), // Vivid Electric Blue
            Color(0xFF00C6FF), // Bright Cyan Blue
            Color(0xFFFFEA00), // Bright Canary Yellow
            Color(0xFFFFB300)  // Golden Amber
        ),
        start = Offset(offsetAnim * 0.4f, 0f),
        end = Offset(offsetAnim + 300f, 400f)
    )
}

@Composable
fun GradientFavoriteIcon(
    modifier: Modifier = Modifier,
    imageVector: ImageVector = Icons.Default.Favorite,
    contentDescription: String? = "Favorite"
) {
    val gradient = getAnimatedBlueYellowGradient()
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = Color.White,
        modifier = modifier
            .graphicsLayer(alpha = 0.99f)
            .drawWithCache {
                onDrawWithContent {
                    drawContent()
                    drawRect(
                        brush = gradient,
                        blendMode = BlendMode.SrcAtop
                    )
                }
            }
    )
}

@Composable
fun AnimatedFavoriteButton(
    isFavorite: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 34.dp,
    iconSize: Dp = 18.dp
) {
    var scaleState by remember { mutableFloatStateOf(1f) }
    val scale by animateFloatAsState(
        targetValue = scaleState,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        finishedListener = { scaleState = 1f },
        label = "fav_button_bounce"
    )

    IconButton(
        onClick = {
            scaleState = 1.25f
            onToggle()
        },
        modifier = modifier
            .size(buttonSize)
            .scale(scale)
            .clip(CircleShape)
            .background(
                if (isFavorite) Color(0x33FF2E93)
                else Color(0x1AFFFFFF)
            )
            .border(
                width = 1.dp,
                color = if (isFavorite) CyberTheme.WavePink.copy(alpha = 0.65f) else Color(0x18FFFFFF),
                shape = CircleShape
            )
    ) {
        Icon(
            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            contentDescription = if (isFavorite) "Remove Favorite" else "Add Favorite",
            tint = if (isFavorite) CyberTheme.WavePink else Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(iconSize)
        )
    }
}

// ============================================================
//  FAVORITES SCREEN
// ============================================================
@Composable
fun FavoritesScreen(
    viewModel: MainViewModel,
    onNavigateToStations: () -> Unit
) {
    val accentColor = CyberTheme.getAccentColor(viewModel.accentColorId.collectAsState().value)
    val favoriteList by viewModel.favoriteStations.collectAsState(initial = emptyList())
    val currentStation by viewModel.currentStation.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val glassStyle by viewModel.glassStyle.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var isGridView by remember { mutableStateOf(false) }

    // Filter favorites if user types in search
    val filteredFavorites = remember(favoriteList, searchQuery) {
        if (searchQuery.isBlank()) favoriteList
        else favoriteList.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                    it.category.contains(searchQuery, ignoreCase = true) ||
                    it.location.contains(searchQuery, ignoreCase = true)
        }
    }

    // Heartbeat pulsing transition for header accent
    val infiniteTransition = rememberInfiniteTransition(label = "fav_heartbeat")
    val heartScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heart_scale"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberTheme.AppBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Animated Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0F172A))
                        .border(
                            width = 2.dp,
                            brush = getAnimatedBlueYellowGradient(),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0072FF).copy(alpha = glowAlpha * 0.25f))
                    )
                    GradientFavoriteIcon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Favorites",
                        modifier = Modifier
                            .size(24.dp)
                            .scale(heartScale)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Favorites",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        // Count Badge with Blue-Yellow Gradient
                        AnimatedContent(
                            targetState = favoriteList.size,
                            transitionSpec = {
                                (fadeIn() + scaleIn()).togetherWith(fadeOut() + scaleOut())
                            },
                            label = "badge_count"
                        ) { count ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(getAnimatedBlueYellowGradient())
                                    .padding(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "$count",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.Black
                                )
                            }
                        }
                    }
                    Text(
                        text = "Your curated radio collection",
                        fontSize = 12.sp,
                        color = CyberTheme.TextMuted
                    )
                }
            }

            // View toggle (Grid / List) if list is not empty
            if (favoriteList.isNotEmpty()) {
                IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CyberTheme.getGlassBackground(glassStyle))
                        .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.Default.ViewList else Icons.Default.GridView,
                        contentDescription = "Toggle Layout",
                        tint = Color(0xFFFFEA00)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (favoriteList.isEmpty()) {
            // Animated Empty State
            AnimatedEmptyFavorites(
                accentColor = accentColor,
                glowAlpha = glowAlpha,
                heartScale = heartScale,
                onNavigateToStations = onNavigateToStations
            )
        } else {
            // Quick Search Bar if favorite count >= 3
            if (favoriteList.size >= 3) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search saved stations...",
                            fontSize = 13.sp,
                            color = CyberTheme.TextMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = Color(0xFF00C6FF)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear",
                                    tint = CyberTheme.TextMuted
                                )
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CyberTheme.getGlassBackground(glassStyle),
                        unfocusedContainerColor = CyberTheme.getGlassBackground(glassStyle),
                        focusedBorderColor = Color(0xFFFFEA00),
                        unfocusedBorderColor = Color(0x22FFFFFF),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
            }

            // Quick Shuffle / Play All Banner with Blue & Yellow Gradient Touch
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF003D99),
                                Color(0xFF1E1035),
                                CyberTheme.CardBackground
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = getAnimatedBlueYellowGradient(),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "COLLECTION QUICK PLAY",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFEA00),
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Tune into your saved radio streams",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    IconButton(
                        onClick = {
                            val target = favoriteList.randomOrNull() ?: favoriteList.firstOrNull()
                            target?.let { viewModel.playStation(it) }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(getAnimatedBlueYellowGradient())
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Shuffle Favorites",
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Content view (Grid or List with smooth transition)
            AnimatedContent(
                targetState = isGridView,
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.95f)).togetherWith(fadeOut() + scaleOut(targetScale = 0.95f))
                },
                label = "fav_view_mode",
                modifier = Modifier.weight(1f)
            ) { isGrid ->
                if (filteredFavorites.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No favorites match '$searchQuery'",
                            fontSize = 14.sp,
                            color = CyberTheme.TextMuted
                        )
                    }
                } else if (isGrid) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 120.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = filteredFavorites,
                            key = { _, station -> station.id }
                        ) { index, station ->
                            FavoriteGridCard(
                                station = station,
                                isActive = currentStation?.id == station.id,
                                isPlaying = currentStation?.id == station.id && isPlaying,
                                accentColor = accentColor,
                                onPlayClick = { viewModel.playStation(station) },
                                onFavClick = { viewModel.toggleFavorite(station.id) },
                                index = index
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 120.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = filteredFavorites,
                            key = { _, station -> station.id }
                        ) { index, station ->
                            FavoriteListCard(
                                station = station,
                                isActive = currentStation?.id == station.id,
                                isPlaying = currentStation?.id == station.id && isPlaying,
                                accentColor = accentColor,
                                onPlayClick = { viewModel.playStation(station) },
                                onFavClick = { viewModel.toggleFavorite(station.id) },
                                index = index
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnimatedEqualizerIcon(
    color: Color = Color.White,
    size: Dp = 18.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "eq_anim")
    val h1 by infiniteTransition.animateFloat(
        initialValue = 0.2f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(400, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
        label = "eq_h1"
    )
    val h2 by infiniteTransition.animateFloat(
        initialValue = 0.8f, targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(550, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
        label = "eq_h2"
    )
    val h3 by infiniteTransition.animateFloat(
        initialValue = 0.4f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(450, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
        label = "eq_h3"
    )

    Row(
        modifier = Modifier.size(size),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .fillMaxHeight(h1)
                .clip(CircleShape)
                .background(color)
        )
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .fillMaxHeight(h2)
                .clip(CircleShape)
                .background(color)
        )
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .fillMaxHeight(h3)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun AnimatedEmptyFavorites(
    accentColor: Color,
    glowAlpha: Float,
    heartScale: Float,
    onNavigateToStations: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "empty_fav_anim")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floating"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 100.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Floating Animated Glowing Heart Halo Container
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(160.dp)
                    .offset(y = floatOffset.dp)
            ) {
                // Rotating Outer Gradient Ring
                Box(
                    modifier = Modifier
                        .size(150.dp)
                        .rotate(rotationAngle)
                        .clip(CircleShape)
                        .background(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color(0xFF0072FF).copy(alpha = glowAlpha * 0.5f),
                                    Color(0xFFFFEA00).copy(alpha = glowAlpha * 0.7f),
                                    Color(0xFF00C6FF).copy(alpha = glowAlpha * 0.4f),
                                    Color(0xFF0072FF).copy(alpha = glowAlpha * 0.5f)
                                )
                            )
                        )
                )

                // Inner Dark Circle with Animated Heart
                Box(
                    modifier = Modifier
                        .size(118.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0B132B))
                        .border(
                            width = 2.dp,
                            brush = getAnimatedBlueYellowGradient(),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    GradientFavoriteIcon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Empty Favorites",
                        modifier = Modifier
                            .size(52.dp)
                            .scale(heartScale)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Animated Dancing Soundwave Bars
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                repeat(9) { barIndex ->
                    val barHeight by infiniteTransition.animateFloat(
                        initialValue = 6f,
                        targetValue = 32f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(350 + barIndex * 120, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "bar_$barIndex"
                    )
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(barHeight.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (barIndex % 2 == 0) Color(0xFF0072FF) else Color(0xFFFFEA00)
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Vibrant Animated Explore Button
            Button(
                onClick = onNavigateToStations,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(),
                modifier = Modifier
                    .height(50.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(getAnimatedBlueYellowGradient())
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Explore,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Explore Stations",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.Black
                    )
                }
            }
        }
    }
}

@Composable
fun FavoriteGridCard(
    station: Station,
    isActive: Boolean,
    isPlaying: Boolean,
    accentColor: Color,
    onPlayClick: () -> Unit,
    onFavClick: () -> Unit,
    index: Int
) {
    val context = LocalContext.current
    var isPressed by remember { mutableStateOf(false) }

    // Entrance scale animation
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }
    val cardEntranceScale by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.85f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "card_entrance"
    )

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else cardEntranceScale,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "grid_card_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (isActive) Color(0xFF003D99).copy(alpha = 0.25f)
                else CyberTheme.CardBackground
            )
            .border(
                width = if (isActive) 2.dp else 1.dp,
                brush = if (isActive) getAnimatedBlueYellowGradient() else Brush.linearGradient(listOf(Color(0x1AFFFFFF), Color(0x1AFFFFFF))),
                shape = RoundedCornerShape(20.dp)
            )
            .clickable {
                isPressed = !isPressed
                onPlayClick()
            }
            .padding(12.dp)
    ) {
        Column {
            // Square Cover Art Container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF151828))
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(station.image)
                        .crossfade(true)
                        .build(),
                    contentDescription = station.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Dark gradient overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.3f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.7f)
                                )
                            )
                        )
                )

                // Animated Favorite Heart Button (Top-Right)
                AnimatedFavoriteButton(
                    isFavorite = true,
                    onToggle = onFavClick,
                    buttonSize = 34.dp,
                    iconSize = 18.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )

                // Playing Equalizer Animation Overlay (Bottom-Left)
                if (isPlaying) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(getAnimatedBlueYellowGradient())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedEqualizerIcon(color = Color.Black, size = 12.dp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "LIVE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Station Name
            Text(
                text = station.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Category tag
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = station.category,
                    fontSize = 11.sp,
                    color = Color(0xFFFFEA00),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (station.location.isNotEmpty()) {
                    Text(
                        text = station.location,
                        fontSize = 10.sp,
                        color = CyberTheme.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun FavoriteListCard(
    station: Station,
    isActive: Boolean,
    isPlaying: Boolean,
    accentColor: Color,
    onPlayClick: () -> Unit,
    onFavClick: () -> Unit,
    index: Int
) {
    val context = LocalContext.current

    // Entrance animation
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }
    val cardEntranceScale by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.9f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "list_card_entrance"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .scale(cardEntranceScale)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (isActive) Color(0xFF003D99).copy(alpha = 0.25f)
                else CyberTheme.CardBackground
            )
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                brush = if (isActive) getAnimatedBlueYellowGradient() else Brush.linearGradient(listOf(Color(0x1AFFFFFF), Color(0x1AFFFFFF))),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onPlayClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Station Image with play state overlay
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF151828))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(station.logo)
                    .crossfade(true)
                    .build(),
                contentDescription = station.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0072FF).copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedEqualizerIcon(color = Color.White, size = 18.dp)
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        // Station Info: Name, Slogan, Location, Category
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = station.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (isActive) Color(0xFFFFEA00) else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (station.slogan.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = station.slogan,
                    fontSize = 12.sp,
                    color = CyberTheme.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = station.category,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF00E5FF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (station.location.isNotEmpty()) {
                    Text(
                        text = " • ${station.location}",
                        fontSize = 11.sp,
                        color = CyberTheme.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Animated Favorite Toggle Heart Button
        AnimatedFavoriteButton(
            isFavorite = true,
            onToggle = onFavClick,
            buttonSize = 38.dp,
            iconSize = 20.dp
        )
    }
}

// ============================================================
//  STATION ITEMS (ROW AND GRID)
// ============================================================
@Composable
fun StationItemRow(
    station: Station,
    isActive: Boolean,
    isPlaying: Boolean,
    accentColor: Color,
    onPlayClick: () -> Unit,
    onFavClick: () -> Unit,
    viewModel: MainViewModel,
    showPlayButton: Boolean = false
) {
    val context = LocalContext.current
    val isFav by viewModel.isFavorite(station.id).collectAsState(initial = false)

    val rowBorderModifier = if (isActive) {
        Modifier.border(
            width = 1.2.dp,
            brush = Brush.linearGradient(CyberTheme.WaveGradientColors),
            shape = RoundedCornerShape(16.dp)
        )
    } else {
        Modifier.border(
            width = 1.dp,
            color = Color(0x0EFFFFFF),
            shape = RoundedCornerShape(16.dp)
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isActive) CyberTheme.CardHover else CyberTheme.CardBackground)
            .then(rowBorderModifier)
            .clickable { onPlayClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(station.logo)
                .crossfade(true)
                .build(),
            contentDescription = station.name,
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (isActive) 1.5.dp else 1.dp,
                    brush = if (isActive) Brush.linearGradient(CyberTheme.WaveGradientColors) else Brush.linearGradient(listOf(Color(0x11FFFFFF), Color(0x11FFFFFF))),
                    shape = RoundedCornerShape(12.dp)
                ),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = station.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) CyberTheme.WaveOrange else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (isActive && isPlaying) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        CyberTheme.WaveOrange.copy(alpha = 0.35f),
                                        CyberTheme.WavePink.copy(alpha = 0.35f)
                                    )
                                )
                            )
                            .border(
                                0.6.dp,
                                CyberTheme.WavePink.copy(alpha = 0.70f),
                                RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = "LIVE",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }

            if (station.slogan.isNotBlank()) {
                Text(
                    text = station.slogan,
                    fontSize = 12.sp,
                    color = CyberTheme.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Honest compact stream health indicator dot
                val statusDotColor = when (station.status) {
                    StreamStatus.VERIFIED_WORKING -> Color(0xFF00E676)
                    StreamStatus.CONNECTING -> Color(0xFF00E5FF)
                    StreamStatus.UNVERIFIED -> Color(0xFFFFD54F)
                    StreamStatus.TEMPORARILY_UNAVAILABLE -> Color(0xFFFF8A65)
                    StreamStatus.UNSUPPORTED, StreamStatus.PLAYBACK_FAILED -> Color(0xFFFF5252)
                }
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusDotColor)
                )
                Text(
                    text = station.category,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CyberTheme.WaveOrange.copy(alpha = 0.9f),
                    maxLines = 1
                )
                if (station.isDynamicAir) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF00E5FF).copy(alpha = 0.16f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "AIR",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF00E5FF)
                        )
                    }
                }
                if (station.location.isNotBlank()) {
                    Text(
                        text = "• ${station.location}",
                        fontSize = 11.sp,
                        color = CyberTheme.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Animated Favorite Button
        AnimatedFavoriteButton(
            isFavorite = isFav,
            onToggle = onFavClick,
            buttonSize = 36.dp,
            iconSize = 18.dp
        )
    }
}

@Composable
fun StationGridItem(
    station: Station,
    isActive: Boolean,
    isPlaying: Boolean,
    accentColor: Color,
    onPlayClick: () -> Unit,
    onFavClick: () -> Unit,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val isFav by viewModel.isFavorite(station.id).collectAsState(initial = false)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CyberTheme.CardBackground)
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) accentColor else Color(0x10FFFFFF),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onPlayClick() }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(station.logo)
                    .crossfade(true)
                    .build(),
                contentDescription = station.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            // Overlays
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedFavoriteButton(
                    isFavorite = isFav,
                    onToggle = onFavClick,
                    buttonSize = 30.dp,
                    iconSize = 16.dp
                )

                if (isPlaying) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(getAnimatedBlueYellowGradient())
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedEqualizerIcon(color = Color.Black, size = 10.dp)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "LIVE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = station.name,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (station.slogan.isNotBlank()) {
            Text(
                text = station.slogan,
                fontSize = 11.sp,
                color = CyberTheme.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        Text(
            text = "${station.category} • ${station.location}",
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = accentColor.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

// ============================================================
//  PRO EQUALIZER SCREEN
// ============================================================
@Composable
fun EqualizerScreen(
    viewModel: MainViewModel
) {
    val accentColor = CyberTheme.getAccentColor(viewModel.accentColorId.collectAsState().value)
    val eqEnabled by viewModel.eqEnabled.collectAsState()
    val dolbyEnabled by viewModel.dolbyEnabled.collectAsState()
    val selectedPreset by viewModel.eqPreset.collectAsState()
    val bands by viewModel.eqBands.collectAsState()
    val knobs by viewModel.eqKnobs.collectAsState()

    val presets = listOf("Custom", "Flat", "Rock", "Pop", "Jazz", "Classical", "Bass Boost", "Techno", "Vocal", "Electronic")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberTheme.AppBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // --- 1. HIGH-TECH HEADER & MASTER SWITCH ---
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "PRO EQUALIZER",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF00E5FF).copy(alpha = 0.2f))
                                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "32-BIT DSP",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF00E5FF)
                                )
                            }
                        }
                        Text(
                            text = if (eqEnabled) "Acoustic Engine Active • 48 kHz / 32-Bit Float" else "DSP Bypassed • Flat Direct Output",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (eqEnabled) Color(0xFF00E5FF) else CyberTheme.TextMuted
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Quick Reset Button
                        IconButton(
                            onClick = { viewModel.resetEq() },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0x1AFFFFFF))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset EQ",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Switch(
                            checked = eqEnabled,
                            onCheckedChange = { viewModel.toggleEqEnabled() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = Color(0xFFFFEA00),
                                uncheckedThumbColor = CyberTheme.TextMuted,
                                uncheckedTrackColor = Color(0x22FFFFFF)
                            )
                        )
                    }
                }
            }
        }

        // --- 2. ADVANCED INTERACTIVE FREQUENCY SPECTRUM & CURVE CANVAS ---
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF0B101D), Color(0xFF05070F))
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                if (eqEnabled) Color(0xFF0072FF).copy(alpha = 0.6f) else Color(0x33FFFFFF),
                                if (eqEnabled) Color(0xFFFFEA00).copy(alpha = 0.6f) else Color(0x11FFFFFF)
                            )
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(12.dp)
            ) {
                val infiniteTransition = rememberInfiniteTransition(label = "spectrum_anim")
                val wavePhase by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 6.28f,
                    animationSpec = infiniteRepeatable(tween(2500, easing = LinearEasing), RepeatMode.Restart),
                    label = "wave"
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // A. Grid reference lines (+12dB, 0dB center, -12dB)
                    val centerY = h * 0.5f
                    val topY = h * 0.15f
                    val bottomY = h * 0.85f

                    // Dashed reference lines
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(0f, topY),
                        end = Offset(w, topY),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = if (eqEnabled) Color(0xFF00E5FF).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.12f),
                        start = Offset(0f, centerY),
                        end = Offset(w, centerY),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(0f, bottomY),
                        end = Offset(w, bottomY),
                        strokeWidth = 1.dp.toPx()
                    )

                    // B. Dynamic FFT Background Bars (Audio reactive simulation)
                    val barCount = 36
                    val barGap = 4.dp.toPx()
                    val totalBarWidth = (w - (barCount - 1) * barGap) / barCount

                    for (i in 0 until barCount) {
                        val progress = i / (barCount - 1f)
                        // Interpolate current band value for position
                        val bandIdx = (progress * 4).toInt().coerceIn(0, 4)
                        val bandVal = bands[bandIdx] / 100f

                        val animHeight = if (eqEnabled) {
                            val wave1 = sin(wavePhase + i * 0.35f) * 0.25f + 0.35f
                            val wave2 = cos(wavePhase * 1.5f + i * 0.2f) * 0.15f + 0.15f
                            (wave1 + wave2) * h * 0.55f * (0.4f + bandVal * 0.6f)
                        } else {
                            h * 0.08f
                        }

                        val barX = i * (totalBarWidth + barGap)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFFF007F).copy(alpha = if (eqEnabled) 0.5f else 0.15f),
                                    Color(0xFF0072FF).copy(alpha = if (eqEnabled) 0.4f else 0.1f)
                                )
                            ),
                            topLeft = Offset(barX, h - animHeight),
                            size = Size(totalBarWidth, animHeight),
                            cornerRadius = CornerRadius(2.dp.toPx())
                        )
                    }

                    // C. Smooth Bézier EQ Frequency Curve connecting 5 Bands
                    val points = mutableListOf<Offset>()
                    val xPositions = listOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f)
                    for (i in 0..4) {
                        val px = w * xPositions[i]
                        val bandVal = bands[i] // 0 to 100
                        val py = centerY - ((bandVal - 50) / 50f) * (centerY - topY)
                        points.add(Offset(px, py))
                    }

                    // Smooth Path
                    val curvePath = Path().apply {
                        moveTo(0f, centerY)
                        lineTo(points[0].x * 0.5f, (points[0].y + centerY) / 2)

                        for (i in 0 until points.size - 1) {
                            val p1 = points[i]
                            val p2 = points[i + 1]
                            val cx = (p1.x + p2.x) / 2f
                            cubicTo(cx, p1.y, cx, p2.y, p2.x, p2.y)
                        }
                        lineTo(w, centerY)
                    }

                    // Curve Fill Gradient
                    val fillPath = Path().apply {
                        addPath(curvePath)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                if (eqEnabled) Color(0xFFFFEA00).copy(alpha = 0.25f) else Color(0x05FFFFFF),
                                if (eqEnabled) Color(0xFF0072FF).copy(alpha = 0.05f) else Color.Transparent
                            )
                        )
                    )

                    // Glowing Stroke Line
                    drawPath(
                        path = curvePath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFF00E5FF), Color(0xFFFFEA00), Color(0xFFFF007F))
                        ),
                        style = Stroke(
                            width = if (eqEnabled) 3.5.dp.toPx() else 1.5.dp.toPx(),
                            cap = StrokeCap.Round
                        ),
                        alpha = if (eqEnabled) 1f else 0.4f
                    )

                    // Draw Interactive Band Nodes
                    points.forEachIndexed { idx, pt ->
                        // Halo ring
                        if (eqEnabled) {
                            drawCircle(
                                color = Color(0xFFFFEA00).copy(alpha = 0.3f),
                                radius = 9.dp.toPx(),
                                center = pt
                            )
                        }
                        drawCircle(
                            color = Color.White,
                            radius = 4.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = if (eqEnabled) Color(0xFF0072FF) else Color.Gray,
                            radius = 2.5.dp.toPx(),
                            center = pt
                        )
                    }
                }

                // dB Labels overlay (Top Left & Top Right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "+12 dB", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.4f))
                    Text(text = "0 dB", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00E5FF).copy(alpha = 0.7f))
                    Text(text = "-12 dB", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.4f))
                }

                // Frequency Axis Labels at Bottom
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz").forEach { freq ->
                        Text(
                            text = freq,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CyberTheme.TextMuted
                        )
                    }
                }
            }
        }

        // --- 3. PRESETS CHIP CAROUSEL ---
        item {
            Column {
                Text(
                    text = "Acoustic Presets",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = 0.5.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    itemsIndexed(presets) { _, preset ->
                        val isSelected = selectedPreset == preset

                        val (presetIcon, presetColor) = when (preset) {
                            "Flat" -> Icons.Default.Tune to Color(0xFF00C6FF)
                            "Rock" -> Icons.Default.GraphicEq to Color(0xFFFF007F)
                            "Pop" -> Icons.Default.Equalizer to Color(0xFFFFEA00)
                            "Jazz" -> Icons.Default.MusicNote to Color(0xFF9000FF)
                            "Classical" -> Icons.Default.MusicVideo to Color(0xFF00E5FF)
                            "Bass Boost" -> Icons.Default.FlashOn to Color(0xFFFF3D00)
                            "Techno" -> Icons.Default.AutoFixHigh to Color(0xFF00FF66)
                            "Vocal" -> Icons.Default.Mic to Color(0xFFFF00E5)
                            "Electronic" -> Icons.Default.Headset to Color(0xFF0072FF)
                            else -> Icons.Default.Tune to Color(0xFFFFEA00)
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) presetColor.copy(alpha = 0.25f) else CyberTheme.CardBackground
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) presetColor else Color(0x1FFFFFFF),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    if (!eqEnabled) viewModel.toggleEqEnabled()
                                    viewModel.setEqPreset(preset)
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = presetIcon,
                                    contentDescription = null,
                                    tint = if (isSelected) presetColor else CyberTheme.TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = preset,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else CyberTheme.TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- 4. 5-BAND PRECISION GRAPHIC SLIDERS ---
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CyberTheme.CardBackground)
                    .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "5-Band Graphic Faders",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Text(
                        text = "Range: ±12 dB",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyberTheme.TextMuted
                    )
                }

                val bandNames = listOf(
                    "BASS" to "60 Hz",
                    "LOW MID" to "230 Hz",
                    "MID" to "910 Hz",
                    "HIGH MID" to "3.6 kHz",
                    "TREBLE" to "14 kHz"
                )

                bandNames.forEachIndexed { index, (name, freq) ->
                    val bandVal = bands[index]
                    val db = ((bandVal - 50) / 50f) * 12

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = name,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = freq,
                                    fontSize = 10.sp,
                                    color = CyberTheme.TextMuted
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        when {
                                            db > 0 -> Color(0xFFFFEA00).copy(alpha = 0.15f)
                                            db < 0 -> Color(0xFF0072FF).copy(alpha = 0.15f)
                                            else -> Color(0x22FFFFFF)
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${if (db > 0) "+" else ""}${String.format(Locale.US, "%.1f", db)} dB",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = when {
                                        db > 0 -> Color(0xFFFFEA00)
                                        db < 0 -> Color(0xFF00C6FF)
                                        else -> Color.White
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Step Decrease -1dB
                            IconButton(
                                onClick = { viewModel.updateEqBand(index, (bandVal - 4).coerceAtLeast(0)) },
                                enabled = eqEnabled,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x1AFFFFFF))
                            ) {
                                Text("-", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            // Main Precision Slider
                            Slider(
                                value = bandVal.toFloat(),
                                onValueChange = { viewModel.updateEqBand(index, it.toInt()) },
                                valueRange = 0f..100f,
                                enabled = eqEnabled,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = if (db >= 0) Color(0xFFFFEA00) else Color(0xFF0072FF),
                                    inactiveTrackColor = Color(0x1AFFFFFF)
                                ),
                                modifier = Modifier.weight(1f)
                            )

                            Spacer(modifier = Modifier.width(6.dp))

                            // Step Increase +1dB
                            IconButton(
                                onClick = { viewModel.updateEqBand(index, (bandVal + 4).coerceAtMost(100)) },
                                enabled = eqEnabled,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x1AFFFFFF))
                            ) {
                                Text("+", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }

        // --- 5. DOLBY SPATIAL AUDIO PROCESSOR ---
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFF140D2B), Color(0xFF0B142B))
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                if (dolbyEnabled) Color(0xFF9000FF) else Color(0x22FFFFFF),
                                if (dolbyEnabled) Color(0xFF00E5FF) else Color(0x11FFFFFF)
                            )
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (dolbyEnabled) Color(0xFF9000FF).copy(alpha = 0.3f) else Color(0x22FFFFFF)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SurroundSound,
                                contentDescription = "Dolby Spatial",
                                tint = if (dolbyEnabled) Color(0xFF00E5FF) else CyberTheme.TextMuted,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = "Dolby 3D Spatial Audio",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Dynamic binaural headstage & width expansion",
                                fontSize = 11.sp,
                                color = CyberTheme.TextMuted
                            )
                        }
                    }

                    Switch(
                        checked = dolbyEnabled,
                        onCheckedChange = { viewModel.toggleDolbyEnabled() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = Color(0xFF00E5FF),
                            uncheckedThumbColor = CyberTheme.TextMuted,
                            uncheckedTrackColor = Color(0x22FFFFFF)
                        )
                    )
                }
            }
        }

        // --- 6. ADVANCED ROTARY ACOUSTIC TUNING KNOBS ---
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CyberTheme.CardBackground)
                    .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Acoustic Rotary Controls",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Drag knob up / down",
                        fontSize = 10.sp,
                        color = CyberTheme.TextMuted
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    val knobData = listOf(
                        "Surround" to Color(0xFF00E5FF),
                        "Clarity" to Color(0xFFFFEA00),
                        "Sub Bass" to Color(0xFFFF007F),
                        "Punch" to Color(0xFF00FF66),
                        "Presence" to Color(0xFF9000FF)
                    )

                    knobData.forEachIndexed { index, (name, knobColor) ->
                        val value = knobs[index]
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularKnob(
                                value = value,
                                onValueChange = { viewModel.updateEqKnob(index, it) },
                                accentColor = knobColor,
                                enabled = eqEnabled,
                                size = 52.dp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = name,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (eqEnabled) Color.White else CyberTheme.TextMuted
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (eqEnabled) Color(0x22FFFFFF) else Color.Transparent)
                                        .clickable(enabled = eqEnabled) {
                                            viewModel.updateEqKnob(index, (value - 5).coerceAtLeast(0))
                                        }
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text("-", color = if (eqEnabled) Color.White else Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                }

                                Text(
                                    text = "$value%",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (eqEnabled) knobColor else CyberTheme.TextMuted,
                                    modifier = Modifier.padding(horizontal = 2.dp)
                                )

                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (eqEnabled) Color(0x22FFFFFF) else Color.Transparent)
                                        .clickable(enabled = eqEnabled) {
                                            viewModel.updateEqKnob(index, (value + 5).coerceAtMost(100))
                                        }
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text("+", color = if (eqEnabled) Color.White else Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================
//  PRO METALLIC ROTARY KNOB WITH LED RING
// ============================================================
@Composable
fun CircularKnob(
    value: Int, // 0 - 100
    onValueChange: (Int) -> Unit,
    accentColor: Color,
    enabled: Boolean,
    size: Dp
) {
    val currentVal by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentEnabled by rememberUpdatedState(enabled)
    val angle = (value / 100f) * 270f - 135f // -135deg to +135deg sweep

    var dragVal by remember(value) { mutableStateOf(value.toFloat()) }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF282C3D), Color(0xFF0E111B))
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        if (enabled) accentColor.copy(alpha = 0.8f) else Color(0x33FFFFFF),
                        Color(0x11FFFFFF)
                    )
                ),
                shape = CircleShape
            )
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = {
                        dragVal = currentVal.toFloat()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val sensitivity = 0.75f
                        val delta = (-dragAmount.y + dragAmount.x) * sensitivity
                        dragVal = (dragVal + delta).coerceIn(0f, 100f)
                        currentOnValueChange(dragVal.toInt())
                    }
                )
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures {
                    val nextVal = if (currentVal >= 100) 0 else (currentVal + 10).coerceAtMost(100)
                    dragVal = nextVal.toFloat()
                    currentOnValueChange(nextVal)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Outer LED Arc Track
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val strokeWidth = 2.5.dp.toPx()
            // Inactive track
            drawArc(
                color = Color.White.copy(alpha = 0.1f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            // Active LED track
            if (enabled && value > 0) {
                drawArc(
                    color = accentColor,
                    startAngle = 135f,
                    sweepAngle = (value / 100f) * 270f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        // Metallic Inner Cap
        Box(
            modifier = Modifier
                .size(size * 0.65f)
                .clip(CircleShape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF383E54), Color(0xFF1B1E2B))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
        )

        // Rotary Indicator Dot
        Box(
            modifier = Modifier
                .fillMaxSize()
                .rotate(angle)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (enabled) Color.White else Color.Gray)
                    .align(Alignment.TopCenter)
                    .offset(y = 5.dp)
            )
        }
    }
}

data class AvatarOption(val id: String, val name: String, val seed: String, val style: String = "micah")

val ALL_AVATAR_OPTIONS = listOf(
    AvatarOption("01", "Neon Boy", "NeonBoy", "micah"),
    AvatarOption("02", "Neon Girl", "NeonGirl", "micah"),
    AvatarOption("03", "Cyber DJ", "CyberDJ", "micah"),
    AvatarOption("04", "Music Lover", "MusicLover", "micah"),
    AvatarOption("05", "Wave Rider", "WaveRider", "micah"),
    AvatarOption("06", "Neon Gamer", "NeonGamer", "micah"),
    AvatarOption("07", "Chill Listener", "ChillListener", "micah"),
    AvatarOption("08", "Beat Master", "BeatMaster", "micah"),
    AvatarOption("09", "Bass Hunter", "BassHunter", "micah"),
    AvatarOption("10", "Synth King", "SynthKing", "micah"),
    AvatarOption("11", "Cyber Queen", "CyberQueen", "micah"),
    AvatarOption("12", "Galaxy Girl", "GalaxyGirl", "micah"),
    AvatarOption("13", "Anime Boy", "AnimeBoy", "micah"),
    AvatarOption("14", "Anime Girl", "AnimeGirl", "micah"),
    AvatarOption("15", "Future Hacker", "FutureHacker", "micah"),
    AvatarOption("16", "Neon Ninja", "NeonNinja", "micah"),
    AvatarOption("17", "Space DJ", "SpaceDJ", "micah"),
    AvatarOption("18", "Cyber Samurai", "CyberSamurai", "micah"),
    AvatarOption("19", "Tech Wizard", "TechWizard", "micah"),
    AvatarOption("20", "Night Runner", "NightRunner", "micah"),
    AvatarOption("21", "Wave Robot", "WaveRobot", "bottts"),
    AvatarOption("22", "Music Bot", "MusicBot", "bottts"),
    AvatarOption("23", "AI Listener", "AIListener", "bottts"),
    AvatarOption("24", "Neon Android", "NeonAndroid", "bottts"),
    AvatarOption("25", "Pixel Robot", "PixelRobot", "bottts"),
    AvatarOption("26", "Cyber Panda", "CyberPanda", "bottts"),
    AvatarOption("27", "Neon Fox", "NeonFox", "micah"),
    AvatarOption("28", "Neon Wolf", "NeonWolf", "micah"),
    AvatarOption("29", "Cool Cat", "CoolCat", "micah"),
    AvatarOption("30", "Cosmic Owl", "CosmicOwl", "micah"),
    AvatarOption("31", "Blue Dragon", "BlueDragon", "micah"),
    AvatarOption("32", "Pink Phoenix", "PinkPhoenix", "micah"),
    AvatarOption("33", "Lightning Tiger", "LightningTiger", "micah"),
    AvatarOption("34", "Neon Shark", "NeonShark", "micah"),
    AvatarOption("35", "Cyber Eagle", "CyberEagle", "micah"),
    AvatarOption("36", "Electric Lion", "ElectricLion", "micah"),
    AvatarOption("37", "Space Bear", "SpaceBear", "micah"),
    AvatarOption("38", "Neon Rabbit", "NeonRabbit", "micah"),
    AvatarOption("39", "Galaxy Dolphin", "GalaxyDolphin", "micah"),
    AvatarOption("40", "Cyber Snake", "CyberSnake", "micah"),
    AvatarOption("41", "Wave Logo", "WaveLogo", "identicon"),
    AvatarOption("42", "Vinyl Record", "VinylRecord", "identicon"),
    AvatarOption("43", "Headphones", "Headphones", "identicon"),
    AvatarOption("44", "Neon Equalizer", "NeonEqualizer", "identicon"),
    AvatarOption("45", "Music Note", "MusicNote", "identicon")
)

fun getAvatarOptionForSeed(seed: String): AvatarOption {
    return ALL_AVATAR_OPTIONS.find {
        it.seed.equals(seed, ignoreCase = true) ||
        it.name.equals(seed, ignoreCase = true) ||
        it.id == seed ||
        (seed.lowercase().contains("1") && it.id == "01")
    } ?: ALL_AVATAR_OPTIONS[0]
}

fun getAvatarUrlForSeed(seed: String, size: Int = 128): String {
    if (seed.startsWith("file:") || seed.startsWith("content:") || seed.startsWith("http:") || seed.startsWith("https:")) {
        return seed
    }
    val option = getAvatarOptionForSeed(seed)
    return "https://api.dicebear.com/7.x/${option.style}/png?seed=${option.seed}&size=$size&backgroundColor=transparent"
}

// ============================================================
//  PROFILE SCREEN -> Implemented in ProfileScreen.kt
// ============================================================

// ============================================================
//  DYNAMIC STATION ACCENT COLOR RESOLVER
// ============================================================
fun getStationAccentColor(stationName: String, category: String): Color {
    val name = stationName.lowercase()
    return when {
        name.contains("mirchi") || name.contains("love") -> Color(0xFFFF2DAA) // Neon Pink
        name.contains("red") || name.contains("fever") -> Color(0xFFFF2255) // Neon Red
        name.contains("big") || name.contains("city") -> Color(0xFF00D4FF) // Neon Blue
        name.contains("air") || name.contains("vividh") || name.contains("classic") -> Color(0xFF00FF88) // Neon Green
        name.contains("club") || name.contains("dance") || name.contains("edm") -> Color(0xFFFFB700) // Neon Yellow/Orange
        category.contains("Pop", ignoreCase = true) -> Color(0xFFFF2DAA)
        category.contains("Electronic", ignoreCase = true) -> Color(0xFF00E5FF)
        category.contains("Retro", ignoreCase = true) -> Color(0xFFFF9900)
        else -> Color(0xFF9D4EDD) // Neon Purple
    }
}

// ============================================================
//  EMPTY STATE FOR PLAYER SCREEN WHEN NO STATION PLAYING
// ============================================================
@Composable
fun PlayerEmptyState(
    viewModel: MainViewModel,
    onNavigateToStations: () -> Unit,
    accentColor: Color
) {
    val context = LocalContext.current
    val allStations by viewModel.stations.collectAsState()
    val recommendedStations = remember(allStations) { allStations.filter { it.isTrending }.take(8).ifEmpty { allStations.take(8) } }

    val infiniteTransition = rememberInfiniteTransition(label = "empty_player_anim")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080810))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.25f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.3f),
                    radius = size.width * 0.8f
                )
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(top = 24.dp, bottom = 120.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "── WAVE PLAYER ──",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        color = Color.White.copy(alpha = 0.6f)
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentColor.copy(alpha = 0.15f))
                            .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "NO STATION",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(36.dp))
            }

            // Glow Hero Icon
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(150.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .clip(CircleShape)
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = glowAlpha * 0.45f),
                                        Color(0xFF00E5FF).copy(alpha = glowAlpha * 0.2f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(Color(0xFF101220))
                            .border(
                                width = 2.5.dp,
                                brush = Brush.sweepGradient(
                                    colors = listOf(accentColor, Color(0xFF00E5FF), Color(0xFFFF007A), accentColor)
                                ),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Radio,
                            contentDescription = "No Station Playing",
                            tint = accentColor,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
            }

            // Messages
            item {
                Text(
                    text = "No Station Playing",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Choose a radio station to start listening.",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = CyberTheme.TextMuted,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(28.dp))
            }

            // CTA Button
            item {
                Button(
                    onClick = onNavigateToStations,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Explore,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Browse Stations",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(40.dp))
            }

            // Recommended Stations
            if (recommendedStations.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = "Trending",
                                tint = Color(0xFFFF5500),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Recommended Stations",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Text(
                            text = "Trending Now",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }

                itemsIndexed(recommendedStations) { _, recStation ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(CyberTheme.CardBackground)
                            .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(16.dp))
                            .clickable { viewModel.playStation(recStation) }
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(recStation.image)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = recStation.name,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = recStation.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${recStation.category} • ${recStation.location}",
                                    fontSize = 12.sp,
                                    color = CyberTheme.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = { viewModel.playStation(recStation) },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.2f))
                                    .border(1.dp, accentColor, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play",
                                    tint = accentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================
//  ANIMATED LOGO EDGE LIGHTING COMPOSABLE
// ============================================================
@Composable
fun StationLogoEdgeLight(
    station: Station,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Rotation angle: slowly and continuously moves around perimeter (360 degrees) while playing
    val currentAngle = remember(station.id) { Animatable(0f) }

    LaunchedEffect(isPlaying, station.id) {
        if (isPlaying) {
            while (isActive) {
                val target = currentAngle.value + 360f
                currentAngle.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 5200, easing = LinearEasing)
                )
                currentAngle.snapTo(currentAngle.value % 360f)
            }
        } else {
            currentAngle.stop()
        }
    }

    // Smooth transition when playback toggles between playing and paused
    val highlightAlpha by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 400),
        label = "edge_highlight_alpha"
    )

    val glowFactor by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.40f,
        animationSpec = tween(durationMillis = 400),
        label = "edge_glow_factor"
    )

    val baseBorderAlpha by animateFloatAsState(
        targetValue = if (isPlaying) 0.80f else 0.50f,
        animationSpec = tween(durationMillis = 400),
        label = "edge_base_alpha"
    )

    // Smooth multi-color gradient around the perimeter:
    // Pink → Purple → Blue → Cyan → Orange → Pink
    val edgeGradientColors = remember {
        listOf(
            Color(0xFFFF2E93), // Pink
            Color(0xFF8A2BE2), // Purple
            Color(0xFF2979FF), // Blue
            Color(0xFF00E5FF), // Cyan
            Color(0xFFFF7A00), // Orange
            Color(0xFFFF2E93)  // Pink
        )
    }

    // Moving highlight segment stop profile: soft illuminated section (~45 degrees wide)
    val highlightStops = remember {
        arrayOf(
            0.00f to Color.Transparent,
            0.42f to Color.Transparent,
            0.46f to Color.White.copy(alpha = 0.35f),
            0.49f to Color.White.copy(alpha = 0.90f),
            0.50f to Color.White.copy(alpha = 1.0f),
            0.51f to Color.White.copy(alpha = 0.90f),
            0.54f to Color.White.copy(alpha = 0.35f),
            0.58f to Color.Transparent,
            1.00f to Color.Transparent
        )
    }

    val cardShape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .shadow(
                elevation = 14.dp,
                shape = cardShape,
                ambientColor = Color(0x66000000),
                spotColor = Color(0x33FF2E93)
            )
            .drawWithCache {
                val strokeWidth = 6.dp.toPx()
                val halfStroke = strokeWidth / 2f
                val cornerRadius = CornerRadius(28.dp.toPx() - halfStroke, 28.dp.toPx() - halfStroke)
                val centerOffset = Offset(size.width / 2f, size.height / 2f)

                val baseBrush = Brush.sweepGradient(
                    colors = edgeGradientColors,
                    center = centerOffset
                )

                val highlightBrush = Brush.sweepGradient(
                    colorStops = highlightStops,
                    center = centerOffset
                )

                val glowExtra = 3.5.dp.toPx()
                val glowCornerRadius = CornerRadius(cornerRadius.x + glowExtra, cornerRadius.y + glowExtra)

                onDrawWithContent {
                    // 1. Draw the station logo content
                    drawContent()

                    // 2. Soft outer glow/bloom (controlled, extends only slightly outside logo)
                    drawRoundRect(
                        brush = baseBrush,
                        topLeft = Offset(halfStroke - glowExtra, halfStroke - glowExtra),
                        size = Size(size.width - strokeWidth + glowExtra * 2f, size.height - strokeWidth + glowExtra * 2f),
                        cornerRadius = glowCornerRadius,
                        style = Stroke(width = 9.dp.toPx()),
                        alpha = 0.32f * glowFactor
                    )

                    // 3. Clean, thick multi-color gradient border along exact rounded corners
                    drawRoundRect(
                        brush = baseBrush,
                        topLeft = Offset(halfStroke, halfStroke),
                        size = Size(size.width - strokeWidth, size.height - strokeWidth),
                        cornerRadius = cornerRadius,
                        style = Stroke(width = strokeWidth),
                        alpha = baseBorderAlpha
                    )

                    // 4. Moving highlight segment traveling continuously around the border
                    if (highlightAlpha > 0.01f) {
                        val angle = currentAngle.value
                        withTransform({
                            rotate(angle, pivot = centerOffset)
                        }) {
                            // Soft bloom for moving highlight
                            drawRoundRect(
                                brush = highlightBrush,
                                topLeft = Offset(halfStroke - 2.dp.toPx(), halfStroke - 2.dp.toPx()),
                                size = Size(size.width - strokeWidth + 4.dp.toPx(), size.height - strokeWidth + 4.dp.toPx()),
                                cornerRadius = CornerRadius(cornerRadius.x + 2.dp.toPx(), cornerRadius.y + 2.dp.toPx()),
                                style = Stroke(width = 11.dp.toPx()),
                                alpha = 0.45f * highlightAlpha,
                                blendMode = BlendMode.Screen
                            )

                            // Crisp core highlight segment
                            drawRoundRect(
                                brush = highlightBrush,
                                topLeft = Offset(halfStroke, halfStroke),
                                size = Size(size.width - strokeWidth, size.height - strokeWidth),
                                cornerRadius = cornerRadius,
                                style = Stroke(width = strokeWidth * 1.15f),
                                alpha = 0.98f * highlightAlpha,
                                blendMode = BlendMode.Screen
                            )
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(cardShape)
                .background(Color(0xFF10121D)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(station.logo)
                    .crossfade(true)
                    .build(),
                contentDescription = station.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

// ============================================================
//  NOW PLAYING FLAGSHIP CYBERPUNK PLAYER SCREEN
// ============================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onNavigateToStations: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentStation by viewModel.currentStation.collectAsState()
    val allStations by viewModel.stations.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val playbackError by viewModel.playbackErrorMessage.collectAsState()
    val sessionSeconds by viewModel.playbackSessionSeconds.collectAsState()
    val volume by viewModel.volume.collectAsState()
    val isFav by viewModel.isFavorite(currentStation?.id ?: -1).collectAsState(initial = false)
    val activeAudioDevice by viewModel.activeAudioDevice.collectAsState()
    val sleepTimerMins by viewModel.sleepTimerRemaining.collectAsState()
    val isShuffle by viewModel.isShuffleEnabled.collectAsState()
    val isRepeat by viewModel.isRepeatEnabled.collectAsState()

    var showAudioDeviceSheet by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var isNotified by remember { mutableStateOf(false) }
    var isBookmarked by remember { mutableStateOf(false) }

    val station = currentStation
    val dynamicAccent = if (station != null) {
        try {
            Color(android.graphics.Color.parseColor(station.color))
        } catch (e: Exception) {
            getStationAccentColor(station.name, station.category)
        }
    } else {
        Color(0xFFFF2DAA)
    }

    if (station == null) {
        PlayerEmptyState(
            viewModel = viewModel,
            onNavigateToStations = onNavigateToStations,
            accentColor = dynamicAccent
        )
        return
    }

    // Infinite animations for neon ring rotation & pulsing aura & shifting gradient
    val infiniteTransition = rememberInfiniteTransition(label = "player_cyberpunk")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val gradientAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gradientAngle"
    )

    val angleRad = (gradientAngle * Math.PI / 180.0).toFloat()
    val startOffset = Offset(
        x = (kotlin.math.cos(angleRad) * 300f + 300f),
        y = (kotlin.math.sin(angleRad) * 300f + 300f)
    )
    val endOffset = Offset(
        x = (kotlin.math.cos(angleRad + Math.PI.toFloat()) * 300f + 300f),
        y = (kotlin.math.sin(angleRad + Math.PI.toFloat()) * 300f + 300f)
    )

    val continuousGradient = Brush.linearGradient(
        colors = listOf(
            dynamicAccent,
            Color(0xFF00E5FF),
            Color(0xFFFF007A),
            Color(0xFF7000FF),
            Color(0xFFFFB700),
            dynamicAccent
        ),
        start = startOffset,
        end = endOffset
    )

    if (showAudioDeviceSheet) {
        NearbyAudioDeviceSheet(
            viewModel = viewModel,
            onDismiss = { showAudioDeviceSheet = false }
        )
    }

    if (showOptionsSheet && station != null) {
        PlayerOptionsBottomSheet(
            station = station,
            viewModel = viewModel,
            onDismiss = { showOptionsSheet = false },
            onOpenAudioOutput = {
                showOptionsSheet = false
                showAudioDeviceSheet = true
            }
        )
    }

    // Sleep Timer Quick Selection Dialog
    if (showSleepTimerDialog) {
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            containerColor = Color(0xFF141724),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bedtime, contentDescription = null, tint = dynamicAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sleep Timer", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column {
                    Text("Auto turn off playback after selected duration:", fontSize = 12.sp, color = CyberTheme.TextMuted)
                    Spacer(modifier = Modifier.height(12.dp))
                    listOf(15, 30, 45, 60, 0).forEach { mins ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    viewModel.setSleepTimer(mins)
                                    showSleepTimerDialog = false
                                    Toast.makeText(context, if (mins > 0) "Sleep timer set for $mins mins" else "Sleep timer disabled", Toast.LENGTH_SHORT).show()
                                }
                                .padding(vertical = 10.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (mins == 0) "Turn Off Timer" else "$mins Minutes",
                                color = if (sleepTimerMins == mins) dynamicAccent else Color.White,
                                fontWeight = if (sleepTimerMins == mins) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                            if (sleepTimerMins == mins && mins > 0) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = dynamicAccent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) {
                    Text("Close", color = dynamicAccent)
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080810))
    ) {
        // Cyberpunk Glowing Ambient Aura Backdrops
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(dynamicAccent.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.25f),
                    radius = size.width * 0.8f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF00D4FF).copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.8f, size.height * 0.7f),
                    radius = size.width * 0.7f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ============================================================
            // 1. HERO TOP BAR
            // ============================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0x1AFFFFFF))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "── WAVE RADIO ──",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedFavoriteButton(
                        isFavorite = isFav,
                        onToggle = { station?.let { viewModel.toggleFavorite(it.id) } },
                        buttonSize = 40.dp,
                        iconSize = 22.dp
                    )
                }
            }

            // Scrollable Cyberpunk Main Content
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                if (station != null) {
                    // ============================================================
                    // 1. RESTORED OLDER PLAYER UI: CHANNEL LOGO WITH ANIMATED EDGE LIGHTING
                    // ============================================================
                    item {
                        Spacer(modifier = Modifier.height(20.dp))

                        StationLogoEdgeLight(
                            station = station,
                            isPlaying = isPlaying,
                            modifier = Modifier.size(210.dp)
                        )

                        Spacer(modifier = Modifier.height(24.dp))
                    }

                    // ============================================================
                    // 2. STATION INFO: NAME, VERIFIED BADGE, FREQUENCY/DESC & TAGS
                    // ============================================================
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            // Station Title + Verified Badge
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = station.name,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Verified Station",
                                    tint = Color(0xFF00FF88),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Frequency and language / description
                            val freqDesc = buildString {
                                if (station.slogan.isNotBlank()) {
                                    append(station.slogan)
                                } else {
                                    append("All India Radio (AIR)")
                                }
                                if (station.category.isNotBlank()) {
                                    append(" • ")
                                    append(station.category)
                                }
                            }
                            Text(
                                text = freqDesc,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = CyberTheme.TextMuted,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // Metadata Tags: Only Category and Place
                            Row(
                                modifier = Modifier.padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CyberChip(
                                    icon = Icons.Default.MusicNote,
                                    label = station.category.ifBlank { "Radio" },
                                    color = Color(0xFF00D4FF)
                                )
                                CyberChip(
                                    icon = Icons.Default.LocationOn,
                                    label = station.location.ifBlank { "India" },
                                    color = dynamicAccent
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))
                    }

                    // ============================================================
                    // 7. LARGE CYBERPUNK CONTROLS
                    // ============================================================
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Volume Slider Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.VolumeDown, contentDescription = "Volume", tint = CyberTheme.TextMuted, modifier = Modifier.size(20.dp))
                                Slider(
                                    value = volume,
                                    onValueChange = { viewModel.setVolume(it) },
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = dynamicAccent,
                                        inactiveTrackColor = Color(0x22FFFFFF)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp)
                                )
                                Icon(Icons.Default.VolumeUp, contentDescription = "Volume High", tint = CyberTheme.TextMuted, modifier = Modifier.size(20.dp))
                            }

                            // Primary Playback Transport Control Row (Geometric Hexagonal Controls)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HexagonalControlButton(
                                    icon = Icons.Default.SkipPrevious,
                                    contentDescription = "Previous Station",
                                    onClick = { viewModel.prevStation() },
                                    size = 50.dp,
                                    iconSize = 26.dp,
                                    isPrimary = false
                                )

                                Spacer(modifier = Modifier.width(24.dp))

                                // Hexagonal Play/Pause Button
                                HexagonalControlButton(
                                    icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    onClick = { viewModel.togglePlayPause() },
                                    size = 72.dp,
                                    iconSize = 38.dp,
                                    isPrimary = true,
                                    isLoading = isLoading
                                )

                                Spacer(modifier = Modifier.width(24.dp))

                                HexagonalControlButton(
                                    icon = Icons.Default.SkipNext,
                                    contentDescription = "Next Station",
                                    onClick = { viewModel.nextStation() },
                                    size = 50.dp,
                                    iconSize = 26.dp,
                                    isPrimary = false
                                )
                            }

                            AnimatedVisibility(
                                visible = playbackError != null,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                playbackError?.let { errorText ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 16.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0x33FF1744))
                                            .border(1.dp, Color(0xFFFF1744).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Warning,
                                                contentDescription = "Stream Alert",
                                                tint = Color(0xFFFF5252),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = errorText,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { viewModel.clearPlaybackError() },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Dismiss",
                                                    tint = Color.White.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                    }

                    // ============================================================
                    // 9. AI RECOMMENDATION CAROUSEL
                    // ============================================================
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "✨ AI RECOMMENDED FOR YOU",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CyberTheme.TextMuted,
                                    letterSpacing = 1.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(allStations.filter { it.id != station.id }.take(20)) { rec ->
                                    Box(
                                        modifier = Modifier
                                            .width(130.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0x15FFFFFF))
                                            .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(14.dp))
                                            .clickable { viewModel.playStation(rec) }
                                            .padding(10.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            AsyncImage(
                                                model = rec.image,
                                                contentDescription = rec.name,
                                                modifier = Modifier
                                                    .size(70.dp)
                                                    .clip(RoundedCornerShape(10.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = rec.name,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = rec.category,
                                                fontSize = 10.sp,
                                                color = CyberTheme.TextMuted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Tuning in... Select a station to play.", color = CyberTheme.TextMuted)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================
//  NEARBY AUDIO DEVICE & OUTPUT SELECTOR SHEET
// ============================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyAudioDeviceSheet(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = CyberTheme.getAccentColor(viewModel.accentColorId.collectAsState().value)
    val activeDevice by viewModel.activeAudioDevice.collectAsState()
    val audioDevices by viewModel.audioDevices.collectAsState()
    val isScanning by viewModel.isScanningNearby.collectAsState()

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF10121D),
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(48.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.3f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "AUDIO OUTPUT & DEVICES",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Manage Bluetooth, Phone Speaker, or Cast output",
                        fontSize = 11.sp,
                        color = CyberTheme.TextMuted
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewModel.scanNearbyDevices(context) },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0x15FFFFFF))
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(color = accentColor, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Scan Devices",
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Currently Active Output Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor.copy(alpha = 0.12f))
                    .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (activeDevice.iconType) {
                                "bluetooth" -> Icons.Default.Bluetooth
                                "headphones" -> Icons.Default.Headphones
                                "cast" -> Icons.Default.Cast
                                "usb" -> Icons.Default.Router
                                else -> Icons.Default.VolumeUp
                            },
                            contentDescription = activeDevice.typeName,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ACTIVE OUTPUT",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = accentColor,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF00FF88))
                            )
                        }
                        Text(
                            text = activeDevice.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${activeDevice.typeName} • ${activeDevice.distance}",
                                fontSize = 11.sp,
                                color = CyberTheme.TextMuted
                            )
                            if (activeDevice.batteryPercent != null) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "🔋 ${activeDevice.batteryPercent}%",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF00FF88)
                                )
                            }
                        }
                    }

                    if (activeDevice.id != "phone_speaker") {
                        TextButton(
                            onClick = {
                                val speakerDev = audioDevices.find { it.id == "phone_speaker" }
                                    ?: AudioOutputDevice("phone_speaker", "Phone Loudspeaker", "Built-In Speaker", "speaker", "builtin", "Connected", true, true)
                                viewModel.selectAudioDevice(context, speakerDev)
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = accentColor)
                        ) {
                            Text("Phone Speaker", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Categorized Device List
            val builtInDevices = audioDevices.filter { it.category == "builtin" }
            val bluetoothDevices = audioDevices.filter { it.category == "bluetooth" }
            val castDevices = audioDevices.filter { it.category == "cast" }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
            ) {
                // Section 1: Built-in & Wired Outputs
                item {
                    Text(
                        text = "BUILT-IN & WIRED OUTPUTS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = CyberTheme.TextMuted,
                        letterSpacing = 1.sp
                    )
                }

                items(builtInDevices) { device ->
                    AudioDeviceRowItem(
                        device = device,
                        activeDevice = activeDevice,
                        accentColor = accentColor,
                        onSelect = { viewModel.selectAudioDevice(context, device) },
                        onPair = { viewModel.pairBluetoothDevice(context) }
                    )
                }

                // Section 2: Bluetooth Devices
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "BLUETOOTH AUDIO DEVICES",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = CyberTheme.TextMuted,
                            letterSpacing = 1.sp
                        )
                        TextButton(
                            onClick = { viewModel.pairBluetoothDevice(context) },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = "Pair", tint = accentColor, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Pair New Device", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentColor)
                            }
                        }
                    }
                }

                if (bluetoothDevices.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x0AFFFFFF))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No Bluetooth devices paired. Tap Pair New Device above.", fontSize = 11.sp, color = CyberTheme.TextMuted)
                        }
                    }
                } else {
                    items(bluetoothDevices) { device ->
                        AudioDeviceRowItem(
                            device = device,
                            activeDevice = activeDevice,
                            accentColor = accentColor,
                            onSelect = { viewModel.selectAudioDevice(context, device) },
                            onPair = { viewModel.pairBluetoothDevice(context) }
                        )
                    }
                }

                // Section 3: Chromecast & Wireless Cast
                item {
                    Text(
                        text = "CHROMECAST & WIRELESS CAST",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = CyberTheme.TextMuted,
                        letterSpacing = 1.sp
                    )
                }

                if (castDevices.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x0AFFFFFF))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Searching for Cast receivers...", fontSize = 11.sp, color = CyberTheme.TextMuted)
                        }
                    }
                } else {
                    items(castDevices) { device ->
                        AudioDeviceRowItem(
                            device = device,
                            activeDevice = activeDevice,
                            accentColor = accentColor,
                            onSelect = { viewModel.selectAudioDevice(context, device) },
                            onPair = { viewModel.pairBluetoothDevice(context) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // System Native Output Panel Launcher Button
            Button(
                onClick = { viewModel.openSystemMediaOutput(context) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0x1FFFFFFF),
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Devices,
                    contentDescription = "System Output",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Open Native System Media Output Switcher",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun AudioDeviceRowItem(
    device: AudioOutputDevice,
    activeDevice: AudioOutputDevice,
    accentColor: Color,
    onSelect: () -> Unit,
    onPair: () -> Unit
) {
    val isSelected = device.id == activeDevice.id

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) Color(0x22FFFFFF) else Color(0x0AFFFFFF))
            .border(
                width = if (isSelected) 1.dp else 0.5.dp,
                color = if (isSelected) accentColor else Color(0x1AFFFFFF),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onSelect() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (isSelected) accentColor else Color(0x15FFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when (device.iconType) {
                    "bluetooth" -> Icons.Default.Bluetooth
                    "headphones" -> Icons.Default.Headphones
                    "cast" -> Icons.Default.Cast
                    "usb" -> Icons.Default.Router
                    else -> Icons.Default.PhoneAndroid
                },
                contentDescription = device.typeName,
                tint = if (isSelected) Color.White else CyberTheme.TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) Color.White else Color(0xDDFFFFFF)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${device.typeName} • ${device.distance}",
                    fontSize = 10.sp,
                    color = CyberTheme.TextMuted
                )
                if (device.batteryPercent != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${device.batteryPercent}% 🔋",
                        fontSize = 10.sp,
                        color = Color(0xFF00FF88),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (isSelected) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.2f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Connected", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accentColor)
            }
        } else if (device.status == "Connecting...") {
            CircularProgressIndicator(
                color = accentColor,
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
        } else if (device.status == "Paired") {
            TextButton(
                onClick = onSelect,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text("Connect", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentColor)
            }
        } else {
            TextButton(
                onClick = onPair,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text("Pair", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentColor)
            }
        }
    }
}

// ============================================================
//  CYBERPUNK HELPER COMPONENT CHIPS & CARDS
// ============================================================
@Composable
fun CyberChip(
    icon: ImageVector,
    label: String,
    color: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
fun LiveStatCard(
    icon: ImageVector,
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x0EFFFFFF))
            .border(0.5.dp, color.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color.White)
            Text(text = label, fontSize = 9.sp, color = CyberTheme.TextMuted)
        }
    }
}

@Composable
fun QuickActionCard(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x12FFFFFF))
            .border(0.5.dp, color.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = icon, contentDescription = label, tint = color, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
fun TelemetryItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, fontSize = 9.sp, color = CyberTheme.TextMuted, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

// ============================================================
//  PREMIUM PLAYER OPTIONS BOTTOM SHEET
// ============================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerOptionsBottomSheet(
    station: Station,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onOpenAudioOutput: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = CyberTheme.getAccentColor(viewModel.accentColorId.collectAsState().value)
    val sheetState = rememberModalBottomSheetState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF121422),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            // Header Info
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                AsyncImage(
                    model = station.image,
                    contentDescription = station.name,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = station.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(text = "${station.category} • ${station.location}", fontSize = 12.sp, color = CyberTheme.TextMuted)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Options List
            listOf(
                Triple("Equalizer Settings", Icons.Default.Equalizer) {
                    viewModel.toggleEqEnabled()
                    onDismiss()
                    Toast.makeText(context, "Equalizer toggled", Toast.LENGTH_SHORT).show()
                },
                Triple("Add to Favorites", Icons.Default.Favorite) {
                    viewModel.toggleFavorite(station.id)
                    onDismiss()
                },
                Triple("Share Station", Icons.Default.Share) {
                    onDismiss()
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, station.name)
                        putExtra(Intent.EXTRA_TEXT, "Listen to ${station.name} on Wave Radio: ${station.url}")
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share Radio"))
                }
            ).forEach { (title, icon, action) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { action() }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White)
                }
            }
        }
    }
}

/**
 * High-tech animated radio stream seekbar & wave scrubber for flagship Player screen.
 * Features real-time dancing harmonic audio wave bars, sweeping laser light energy shimmer,
 * animated pulsating thumb with glowing halo rings, live buffer offset tracking,
 * and a smooth "Jump to Live" elastic sync button.
 */
@Composable
fun AnimatedCyberSeekBar(
    isPlaying: Boolean,
    sessionSeconds: Long,
    dynamicAccent: Color,
    modifier: Modifier = Modifier
) {
    var scrubProgress by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val animatedProgress = remember { Animatable(1f) }

    val infiniteTransition = rememberInfiniteTransition(label = "seekbar_cyber_anim")

    // Fast rhythm phase for high frequency wave oscillation
    val wavePhase1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase1"
    )

    // Deep harmonic phase for swell
    val wavePhase2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase2"
    )

    // Sweeping laser shimmer across active track
    val laserShimmer by infiniteTransition.animateFloat(
        initialValue = -0.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "laserShimmer"
    )

    // Glowing thumb beacon pulse
    val thumbPulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "thumbPulse"
    )

    // Live dot pulse
    val liveDotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotAlpha"
    )

    val mins = sessionSeconds / 60
    val secs = sessionSeconds % 60
    val formattedSessionTime = String.format(java.util.Locale.US, "%02d:%02d", mins, secs)

    val currentProgress = if (isDragging) scrubProgress else animatedProgress.value
    val isBehindLive = currentProgress < 0.98f
    val secondsBehind = ((1f - currentProgress) * 60).toInt()

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0x18FFFFFF))
            .border(1.dp, Color(0x20FFFFFF), RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // TOP STATUS HEADER
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Live status & Audio format badge
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Pulsing dot
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            (if (isBehindLive) Color(0xFFFFB700) else if (isPlaying) Color(0xFFFF0055) else Color.Gray)
                                .copy(alpha = if (isPlaying) liveDotAlpha else 0.5f)
                        )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isBehindLive) "DELAY BUFFER" else "LIVE STREAM",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                    color = if (isBehindLive) Color(0xFFFFB700) else if (isPlaying) Color(0xFFFF3366) else CyberTheme.TextMuted
                )
                Spacer(modifier = Modifier.width(8.dp))
                // Bitrate Chip
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(dynamicAccent.copy(alpha = 0.18f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "320 KBPS • FLAC",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = dynamicAccent
                    )
                }
            }

            // Elapsed listening time
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = CyberTheme.TextMuted,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = formattedSessionTime,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // INTERACTIVE ANIMATED SEEKBAR TRACK CANVAS
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0D0F18))
                .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(12.dp))
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val p = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            scrubProgress = p
                        },
                        onDragEnd = {
                            isDragging = false
                            if (scrubProgress > 0.95f) {
                                coroutineScope.launch {
                                    animatedProgress.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
                                }
                            } else {
                                coroutineScope.launch {
                                    animatedProgress.snapTo(scrubProgress)
                                }
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val p = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            scrubProgress = p
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val p = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        coroutineScope.launch {
                            if (p > 0.92f) {
                                animatedProgress.animateTo(1f, tween(350, easing = FastOutSlowInEasing))
                            } else {
                                animatedProgress.animateTo(p, tween(250, easing = FastOutSlowInEasing))
                            }
                        }
                    }
                }
        ) {
            val widthPx = constraints.maxWidth.toFloat()
            val heightPx = constraints.maxHeight.toFloat()
            val barCount = 42

            Canvas(modifier = Modifier.fillMaxSize()) {
                val barWidth = widthPx / (barCount * 1.6f)
                val totalSpacing = (widthPx - (barWidth * barCount)) / (barCount + 1)
                val thumbX = currentProgress * widthPx

                // 1. Draw waveform bars
                for (i in 0 until barCount) {
                    val barCenterX = totalSpacing + i * (barWidth + totalSpacing) + barWidth / 2f

                    // Dynamic wave height calculation
                    val waveHeightFactor = if (isPlaying) {
                        val sin1 = kotlin.math.sin(wavePhase1 + i * 0.38f)
                        val cos2 = kotlin.math.cos(wavePhase2 + i * 0.18f)
                        val combined = ((sin1 * 0.6f + cos2 * 0.4f).toFloat() + 1f) / 2f
                        (0.2f + combined * 0.72f).coerceIn(0.18f, 0.95f)
                    } else {
                        0.25f
                    }

                    val barHeight = heightPx * waveHeightFactor
                    val topY = (heightPx - barHeight) / 2f
                    val isPastThumb = barCenterX > thumbX

                    val barColor = if (isPastThumb) {
                        Color(0x28FFFFFF)
                    } else {
                        val fraction = (barCenterX / thumbX.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val r = dynamicAccent.red * (1f - fraction) + (0x00 / 255f) * fraction
                        val g = dynamicAccent.green * (1f - fraction) + (0xE5 / 255f) * fraction
                        val b = dynamicAccent.blue * (1f - fraction) + (0xFF / 255f) * fraction
                        Color(r, g, b, 0.95f)
                    }

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(barCenterX - barWidth / 2f, topY),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }

                // 2. Laser light sweep across active progress
                if (isPlaying && thumbX > 10f) {
                    val sweepCenter = laserShimmer * thumbX
                    val sweepWidth = 70.dp.toPx()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.4f),
                                Color(0xFF00E5FF).copy(alpha = 0.6f),
                                Color.Transparent
                            ),
                            startX = sweepCenter - sweepWidth,
                            endX = sweepCenter + sweepWidth
                        ),
                        topLeft = Offset(0f, 0f),
                        size = Size(thumbX, heightPx)
                    )
                }

                // 3. Vertical laser scrubber guide line
                drawLine(
                    color = Color.White.copy(alpha = 0.85f),
                    start = Offset(thumbX, 4.dp.toPx()),
                    end = Offset(thumbX, heightPx - 4.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // 4. Luminous pulsating thumb
                val thumbRadius = 7.dp.toPx()
                // Outer glow halo
                drawCircle(
                    color = dynamicAccent.copy(alpha = if (isPlaying) 0.35f else 0.15f),
                    radius = thumbRadius * (if (isPlaying) thumbPulse else 1.1f),
                    center = Offset(thumbX, heightPx / 2f)
                )
                // Secondary halo
                drawCircle(
                    color = Color(0xFF00E5FF).copy(alpha = 0.5f),
                    radius = thumbRadius * 1.15f,
                    center = Offset(thumbX, heightPx / 2f)
                )
                // Solid white core
                drawCircle(
                    color = Color.White,
                    radius = thumbRadius,
                    center = Offset(thumbX, heightPx / 2f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // BOTTOM CONTROLS & LIVE JUMP ROW
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Buffer status indicator
            Text(
                text = if (isBehindLive) "-${secondsBehind}s Behind Live Broadcast" else "Live Stream • Real-time Playback",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (isBehindLive) Color(0xFFFFB700) else CyberTheme.TextMuted
            )

            // If behind live, show "JUMP TO LIVE" button; otherwise show dancing spectrum dots
            if (isBehindLive) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFFF0055), Color(0xFFFF4500))))
                        .clickable {
                            coroutineScope.launch {
                                animatedProgress.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.FastForward,
                        contentDescription = "Jump to Live",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "JUMP TO LIVE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            } else {
                // 4 mini animated equalizer spectrum bars
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.height(14.dp)
                ) {
                    listOf(0.4f, 0.9f, 0.6f, 0.8f).forEachIndexed { idx, _ ->
                        val barScale = if (isPlaying) {
                            val wave = kotlin.math.abs(kotlin.math.sin(wavePhase1 + idx * 0.8f)).toFloat()
                            (0.3f + wave * 0.7f)
                        } else {
                            0.3f
                        }
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight(barScale)
                                .clip(RoundedCornerShape(2.dp))
                                .background(dynamicAccent)
                        )
                    }
                }
            }
        }
    }
}

