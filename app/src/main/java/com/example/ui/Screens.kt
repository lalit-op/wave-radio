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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.ui.theme.CyberTheme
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
//  ANIMATED WAVE RADIO SPLASH SCREEN (MATCHING VIDEO SEQUENCE)
// ============================================================
@Composable
fun SplashScreen(onNavigateToMain: () -> Unit) {
    // Stage 1: W soundwave icon
    val wAlpha = remember { Animatable(0f) }
    val wScale = remember { Animatable(0.4f) }

    // Stage 2: Headphones descending
    val headphonesOffset = remember { Animatable(-160f) }
    val headphonesAlpha = remember { Animatable(0f) }

    // Stage 3: Equalizer spectrum bars
    val equalizerAlpha = remember { Animatable(0f) }

    // Stage 4: "WAVE" text & side glow lines
    val waveTextAlpha = remember { Animatable(0f) }
    val waveTextOffsetY = remember { Animatable(30f) }
    val sideLinesWidth = remember { Animatable(0f) }

    // Stage 5: "RADIO" text
    val radioTextAlpha = remember { Animatable(0f) }

    // Stage 6: Tagline text & particles
    val sloganAlpha = remember { Animatable(0f) }

    // Continuous pulse transition for ambient smoke fog
    val infiniteTransition = rememberInfiniteTransition(label = "splash_infinite")
    val smokePulse by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "smoke_pulse"
    )

    // Sequence trigger
    LaunchedEffect(Unit) {
        // Step 1: Reveal 'W' soundwave logo (0.2s)
        delay(200)
        wAlpha.animateTo(1f, tween(600))
        wScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))

        // Step 2: Descend headphones from top onto 'W' (0.8s)
        headphonesAlpha.animateTo(1f, tween(300))
        headphonesOffset.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))

        // Step 3: Reveal equalizer spectrum bars (1.3s)
        equalizerAlpha.animateTo(1f, tween(500))

        // Step 4: Reveal "WAVE" title & expanding side lines (1.8s)
        waveTextAlpha.animateTo(1f, tween(400))
        waveTextOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
        sideLinesWidth.animateTo(50f, tween(600, easing = FastOutSlowInEasing))

        // Step 5: Reveal "RADIO" subtitle (2.4s)
        radioTextAlpha.animateTo(1f, tween(500))

        // Step 6: Reveal slogan (2.9s)
        sloganAlpha.animateTo(1f, tween(600))

        // Hold and transition to main app
        delay(1800)
        onNavigateToMain()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060812)),
        contentAlignment = Alignment.Center
    ) {
        // --- 1. AMBIENT NEON SMOKE & GLOW BACKGROUND ---
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            // Pink Smoke Fog (Top Left)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFF007F).copy(alpha = 0.38f * smokePulse),
                        Color(0xFF7928CA).copy(alpha = 0.16f * smokePulse),
                        Color.Transparent
                    ),
                    center = Offset(width * 0.25f, height * 0.35f),
                    radius = width * 0.7f
                ),
                center = Offset(width * 0.25f, height * 0.35f),
                radius = width * 0.7f
            )

            // Cyan / Blue Smoke Fog (Top Right)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF00E5FF).copy(alpha = 0.38f * smokePulse),
                        Color(0xFF0072FF).copy(alpha = 0.16f * smokePulse),
                        Color.Transparent
                    ),
                    center = Offset(width * 0.75f, height * 0.45f),
                    radius = width * 0.7f
                ),
                center = Offset(width * 0.75f, height * 0.45f),
                radius = width * 0.7f
            )

            // Wet Floor Reflective Gradient at Bottom
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF0B1021).copy(alpha = 0.85f),
                        Color(0xFF060812)
                    ),
                    startY = height * 0.65f,
                    endY = height
                ),
                topLeft = Offset(0f, height * 0.65f),
                size = Size(width, height * 0.35f)
            )
        }

        // --- Floating Sparkle Particles ---
        val particleTransition = rememberInfiniteTransition(label = "particles")
        val particle1Y by particleTransition.animateFloat(
            initialValue = 0f, targetValue = -40f,
            animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Reverse), label = "p1"
        )
        val particle2Y by particleTransition.animateFloat(
            initialValue = 0f, targetValue = -60f,
            animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Reverse), label = "p2"
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            // Ambient Floating Light Dots
            Box(
                modifier = Modifier
                    .offset(x = (-110).dp, y = (-120).dp + particle1Y.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF007F).copy(alpha = 0.8f * sloganAlpha.value))
            )
            Box(
                modifier = Modifier
                    .offset(x = 130.dp, y = (-90).dp + particle2Y.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF00E5FF).copy(alpha = 0.8f * sloganAlpha.value))
            )
            Box(
                modifier = Modifier
                    .offset(x = 80.dp, y = 140.dp + particle1Y.dp)
                    .size(3.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFEA00).copy(alpha = 0.7f * sloganAlpha.value))
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // --- 2. LOGO CONTAINER (HEADPHONES + EQUALIZER + 'W' SOUNDWAVE) ---
                Box(
                    modifier = Modifier.size(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // --- EQUALIZER SPECTRUM BARS (BEHIND LOGO) ---
                    if (equalizerAlpha.value > 0f) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .graphicsLayer(alpha = equalizerAlpha.value)
                                .offset(y = (-10).dp)
                        ) {
                            val barHeights = listOf(0.35f, 0.55f, 0.75f, 0.95f, 0.65f, 0.85f, 1.0f, 0.85f, 0.65f, 0.95f, 0.75f, 0.55f, 0.35f)
                            barHeights.forEachIndexed { index, baseFactor ->
                                val barAnim by infiniteTransition.animateFloat(
                                    initialValue = baseFactor * 0.4f,
                                    targetValue = baseFactor,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(400 + (index % 4) * 150, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "bar_$index"
                                )

                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .height(70.dp * barAnim)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    Color(0xFFFF007F),
                                                    Color(0xFF7928CA),
                                                    Color(0xFF00C6FF)
                                                )
                                            )
                                        )
                                )
                            }
                        }
                    }

                    // --- NEON 'W' SOUNDWAVE ICON ---
                    Box(
                        modifier = Modifier
                            .size(160.dp)
                            .graphicsLayer(
                                alpha = wAlpha.value,
                                scaleX = wScale.value,
                                scaleY = wScale.value
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height

                            // Smooth Curved W Path
                            val glowPath = Path().apply {
                                moveTo(w * 0.15f, h * 0.38f)
                                cubicTo(w * 0.22f, h * 0.80f, w * 0.32f, h * 0.82f, w * 0.40f, h * 0.48f)
                                cubicTo(w * 0.48f, h * 0.22f, w * 0.52f, h * 0.22f, w * 0.60f, h * 0.48f)
                                cubicTo(w * 0.68f, h * 0.82f, w * 0.78f, h * 0.80f, w * 0.85f, h * 0.38f)
                            }

                            // Outer Neon Glow Pass
                            drawPath(
                                path = glowPath,
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color(0xFFFF007F), Color(0xFF9000FF), Color(0xFF00E5FF))
                                ),
                                style = Stroke(width = 24.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                                alpha = 0.35f
                            )

                            // Sharp Core Neon Pass
                            drawPath(
                                path = glowPath,
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFFFF007F),
                                        Color(0xFFD100D1),
                                        Color(0xFF00C6FF),
                                        Color(0xFF00E5FF)
                                    )
                                ),
                                style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }

                    // --- DESCENDING NEON HEADPHONES ---
                    Box(
                        modifier = Modifier
                            .size(230.dp)
                            .graphicsLayer(
                                alpha = headphonesAlpha.value,
                                translationY = headphonesOffset.value
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height

                            // Headphone Headband Arch
                            val headbandPath = Path().apply {
                                moveTo(w * 0.22f, h * 0.52f)
                                cubicTo(w * 0.22f, h * 0.18f, w * 0.78f, h * 0.18f, w * 0.78f, h * 0.52f)
                            }

                            // Headband Glow
                            drawPath(
                                path = headbandPath,
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color(0xFFFF007F), Color(0xFF7928CA), Color(0xFF00E5FF))
                                ),
                                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round),
                                alpha = 0.3f
                            )

                            // Headband Main Arc
                            drawPath(
                                path = headbandPath,
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color(0xFFFF007F), Color(0xFF7928CA), Color(0xFF00E5FF))
                                ),
                                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                            )

                            // Left Ear Pad Capsule
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color(0xFFFF007F), Color(0xFF5500AA))
                                ),
                                topLeft = Offset(w * 0.12f, h * 0.44f),
                                size = Size(w * 0.11f, h * 0.26f),
                                cornerRadius = CornerRadius(12.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.8f),
                                topLeft = Offset(w * 0.12f, h * 0.44f),
                                size = Size(w * 0.11f, h * 0.26f),
                                cornerRadius = CornerRadius(12.dp.toPx()),
                                style = Stroke(width = 1.5.dp.toPx())
                            )

                            // Right Ear Pad Capsule
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color(0xFF0072FF), Color(0xFF00E5FF))
                                ),
                                topLeft = Offset(w * 0.77f, h * 0.44f),
                                size = Size(w * 0.11f, h * 0.26f),
                                cornerRadius = CornerRadius(12.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.8f),
                                topLeft = Offset(w * 0.77f, h * 0.44f),
                                size = Size(w * 0.11f, h * 0.26f),
                                cornerRadius = CornerRadius(12.dp.toPx()),
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // --- 3. TYPOGRAPHY: "WAVE" WITH EXPANDING NEON SIDE LINES ---
                Box(
                    modifier = Modifier
                        .graphicsLayer(
                            alpha = waveTextAlpha.value,
                            translationY = waveTextOffsetY.value
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        // Left Expanding Neon Accent Line
                        Box(
                            modifier = Modifier
                                .width(sideLinesWidth.value.dp)
                                .height(3.dp)
                                .background(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color(0xFFFF007F))
                                    )
                                )
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Text(
                            text = "WAVE",
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = 4.sp,
                            color = Color.White,
                            modifier = Modifier.drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(Color(0xFF00E5FF).copy(alpha = 0.4f), Color.Transparent)
                                    ),
                                    radius = size.width * 0.8f
                                )
                            }
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        // Right Expanding Neon Accent Line
                        Box(
                            modifier = Modifier
                                .width(sideLinesWidth.value.dp)
                                .height(3.dp)
                                .background(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF00E5FF), Color.Transparent)
                                    )
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // --- 4. SUBTITLE: "RADIO" GRADIENT TEXT ---
                Box(
                    modifier = Modifier.graphicsLayer(alpha = radioTextAlpha.value)
                ) {
                    Text(
                        text = "R A D I O",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 6.sp,
                        modifier = Modifier
                            .graphicsLayer(alpha = 0.99f)
                            .drawWithCache {
                                val textGradient = Brush.horizontalGradient(
                                    colors = listOf(Color(0xFFFF007F), Color(0xFF00E5FF))
                                )
                                onDrawWithContent {
                                    drawContent()
                                    drawRect(brush = textGradient, blendMode = BlendMode.SrcAtop)
                                }
                            }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // --- 5. TAGLINE: "FEEL THE MUSIC. LIVE THE WAVE." ---
                Box(
                    modifier = Modifier.graphicsLayer(alpha = sloganAlpha.value)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .width(180.dp)
                                .height(1.dp)
                                .background(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color(0x66FFFFFF), Color.Transparent)
                                    )
                                )
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "FEEL THE MUSIC. LIVE THE WAVE.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.5.sp,
                            color = Color(0xFF00E5FF),
                            textAlign = TextAlign.Center
                        )
                    }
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
    "All Channels",
    "Hindi FM Radios",
    "Bollywood Radios",
    "All India Radios",
    "Artist Radios",
    "Community Radios",
    "Classics Radios",
    "News & Talk",
    "Marathi Radios",
    "Bhakthi Radios",
    "Devotional Radios",
    "Punjabi Radios",
    "Gujarati Radios",
    "North East Radios",
    "Bangla Radios",
    "English Radios"
)

// ============================================================
//  HOME SCREEN
// ============================================================
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToPlayer: () -> Unit,
    onNavigateToStations: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = CyberTheme.getAccentColor(viewModel.accentColorId.collectAsState().value)
    val stationsList by viewModel.stations.collectAsState()
    val currentStation by viewModel.currentStation.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val query by viewModel.searchQuery.collectAsState()
    val filtered by viewModel.filteredStations.collectAsState(initial = emptyList())
    val recentList by viewModel.recentlyPlayedStations.collectAsState(initial = emptyList())

    var greetingText by remember { mutableStateOf("Good Evening") }
    LaunchedEffect(Unit) {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        greetingText = when {
            hour in 5..11 -> "Good Morning"
            hour in 12..16 -> "Good Afternoon"
            hour in 17..21 -> "Good Evening"
            else -> "Good Night"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberTheme.AppBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp)
    ) {
        // Welcome header
        item {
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
                        painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_launcher_foreground),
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
                    color = Color.White,
                    letterSpacing = 1.5.sp
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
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
                placeholder = { Text("Search stations, categories...", color = CyberTheme.TextMuted) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = accentColor) },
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
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = Color(0x33FFFFFF),
                    focusedContainerColor = CyberTheme.CardBackground,
                    unfocusedContainerColor = CyberTheme.CardBackground,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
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
                itemsIndexed(filtered) { index, station ->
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
            // Hero card banner: dynamically switches between clean greeting and music player
            item {
                val bannerStation = currentStation ?: stationsList.firstOrNull()
                val favStations by viewModel.favoriteStations.collectAsState(initial = emptyList())
                val isFav = bannerStation != null && favStations.any { it.id == bannerStation.id }
                val fullGreeting = if (userName.isNotBlank()) "$greetingText, $userName" else greetingText

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(CyberTheme.CardBackground)
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = if (isPlaying) 0.4f else 0.25f),
                                    Color(0x22FFFFFF),
                                    accentColor.copy(alpha = 0.15f)
                                )
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(18.dp)
                ) {
                    AnimatedContent(
                        targetState = isPlaying,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(350)) + expandVertically(animationSpec = tween(350)) togetherWith
                                    fadeOut(animationSpec = tween(350)) + shrinkVertically(animationSpec = tween(350))
                        },
                        label = "BannerGreetingPlayerTransition"
                    ) { activePlaying ->
                        if (activePlaying && bannerStation != null) {
                            // ==========================================
                            // MUSIC IS PLAYING: SHOW PLAYER BANNER
                            // ==========================================
                            Column(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                // Top Header Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF00FF88))
                                        )
                                        Text(
                                            text = "NOW PLAYING",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF00FF88),
                                            letterSpacing = 1.2.sp
                                        )
                                    }

                                    IconButton(
                                        onClick = onNavigateToPlayer,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.OpenInFull,
                                            contentDescription = "Full Player",
                                            tint = CyberTheme.TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                // Middle Row: Station Info
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onNavigateToPlayer() },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF181B2B))
                                    ) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(bannerStation.image)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = bannerStation.name,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.3f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.GraphicEq,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bannerStation.name,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${bannerStation.category} • ${bannerStation.location}",
                                            fontSize = 12.sp,
                                            color = CyberTheme.TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    IconButton(
                                        onClick = { viewModel.toggleFavorite(bannerStation.id) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = "Favorite",
                                            tint = if (isFav) Color(0xFFFF007F) else CyberTheme.TextMuted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // Bottom Row: Player Controls
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0x1A000000))
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { viewModel.prevStation() },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SkipPrevious,
                                            contentDescription = "Previous Station",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = { viewModel.togglePlayPause() },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(accentColor)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Pause,
                                            contentDescription = "Pause",
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = { viewModel.nextStation() },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SkipNext,
                                            contentDescription = "Next Station",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            // ==========================================
                            // NO MUSIC PLAYING: CLEAN TIME-BASED GREETING
                            // ==========================================
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(accentColor.copy(alpha = 0.18f))
                                            .padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = "WAVE RADIO",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = accentColor,
                                            letterSpacing = 1.2.sp
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x15FFFFFF)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Radio,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = fullGreeting,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = "Select any radio station below to start listening to live streams.",
                                    fontSize = 13.sp,
                                    color = CyberTheme.TextMuted,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(28.dp))
            }



            // Quick Category selector
            item {
                Text(
                    text = "Explore Categories",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val categories = STATION_CATEGORIES_LIST
                    itemsIndexed(categories) { _, cat ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(CyberTheme.CardBackground)
                                .border(1.dp, Color(0x0EFFFFFF), RoundedCornerShape(16.dp))
                                .clickable {
                                    viewModel.setActiveCategory(cat)
                                    onNavigateToStations()
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(text = cat, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(28.dp))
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
                }
            }

            val displayList = stationsList.take(9)

            itemsIndexed(displayList) { _, station ->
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBackToHome,
                    modifier = Modifier
                        .size(36.dp)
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
                Text(text = "All Stations", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            IconButton(onClick = onViewStyleToggle) {
                Icon(
                    imageVector = if (viewStyle == "list") Icons.Default.GridView else Icons.Default.List,
                    contentDescription = "Toggle View mode",
                    tint = Color.White
                )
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
                    text = "Search stations, genres, locations...",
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
        val selectedCatIndex = categories.indexOfFirst { it == activeCat || (it == "All Channels" && (activeCat == "All" || activeCat == "All Channels")) }.coerceAtLeast(0)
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
                    selected = (activeCat == cat) || (cat == "All Channels" && (activeCat == "All" || activeCat == "All Channels")),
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
                    itemsIndexed(filteredList) { _, station ->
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
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(filteredList) { _, station ->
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
    buttonSize: Dp = 38.dp,
    iconSize: Dp = 20.dp
) {
    var scaleState by remember { mutableFloatStateOf(1f) }
    val scale by animateFloatAsState(
        targetValue = scaleState,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioHighBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        finishedListener = { scaleState = 1f },
        label = "fav_button_bounce"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "fav_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isFavorite) 1.15f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    IconButton(
        onClick = {
            scaleState = 1.45f
            onToggle()
        },
        modifier = modifier
            .size(buttonSize)
            .scale(scale)
            .clip(CircleShape)
            .background(
                if (isFavorite) Color(0xFF0F172A)
                else Color(0x22FFFFFF)
            )
            .border(
                width = if (isFavorite) 1.5.dp else 0.dp,
                brush = if (isFavorite) getAnimatedBlueYellowGradient() else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)),
                shape = CircleShape
            )
    ) {
        if (isFavorite) {
            GradientFavoriteIcon(
                imageVector = Icons.Default.Favorite,
                contentDescription = "Remove Favorite",
                modifier = Modifier
                    .size(iconSize)
                    .scale(pulseScale)
            )
        } else {
            Icon(
                imageVector = Icons.Default.FavoriteBorder,
                contentDescription = "Add Favorite",
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(iconSize)
            )
        }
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
                        columns = GridCells.Fixed(2),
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
                .size(54.dp)
                .clip(RoundedCornerShape(14.dp))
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

        // Station Info
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = station.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (isActive) Color(0xFFFFEA00) else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = station.category,
                    fontSize = 12.sp,
                    color = CyberTheme.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (station.location.isNotEmpty()) {
                    Text(
                        text = " • ${station.location}",
                        fontSize = 12.sp,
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isActive) CyberTheme.CardHover else CyberTheme.CardBackground)
            .clickable { onPlayClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(station.image)
                .crossfade(true)
                .build(),
            contentDescription = station.name,
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(
                    width = if (isActive) 1.5.dp else 1.dp,
                    color = if (isActive) accentColor else Color(0x11FFFFFF),
                    shape = RoundedCornerShape(10.dp)
                ),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = station.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (isActive) accentColor else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = station.category,
                fontSize = 11.sp,
                color = CyberTheme.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
                    .data(station.image)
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
        Text(
            text = station.category,
            fontSize = 10.sp,
            color = CyberTheme.TextMuted,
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
    val option = getAvatarOptionForSeed(seed)
    return "https://api.dicebear.com/7.x/${option.style}/png?seed=${option.seed}&size=$size&backgroundColor=transparent"
}

// ============================================================
//  PROFILE SCREEN
// ============================================================
@Composable
fun ProfileScreen(
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val accentColor = CyberTheme.getAccentColor(viewModel.accentColorId.collectAsState().value)
    val userName by viewModel.userName.collectAsState()
    val userAvatarSeed by viewModel.userAvatarSeed.collectAsState()
    val favoriteStations by viewModel.favoriteStations.collectAsState(initial = emptyList())
    val streakData by viewModel.streakData.collectAsState()

    val displayName = if (userName.isBlank() || userName == "User") "Wave Radio User" else userName

    var nameInput by remember(userName) { mutableStateOf(displayName) }
    var selectedSeed by remember(userAvatarSeed) { mutableStateOf(userAvatarSeed) }
    var showEditProfile by remember { mutableStateOf(false) }

    // Playback preferences state
    val autoPlayOnLaunch by viewModel.autoPlayOnLaunch.collectAsState()
    var selectedQuality by remember { mutableStateOf("High Quality (320 kbps)") }
    var selectedLanguage by remember { mutableStateOf("English (US)") }

    val avatarOptions = ALL_AVATAR_OPTIONS

    val currentAvatarOption = getAvatarOptionForSeed(selectedSeed)
    
    val imageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                add(SvgDecoder.Factory())
            }
            .build()
    }

    val mainAvatarUrl = getAvatarUrlForSeed(selectedSeed, size = 256)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberTheme.AppBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PROFILE",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "Manage your preferences & account",
                        fontSize = 12.sp,
                        color = CyberTheme.TextMuted
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.2f))
                        .border(1.dp, accentColor, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "VIP MEMBER",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = accentColor,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }

        // Profile Identity Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(CyberTheme.CardBackground)
                    .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(24.dp))
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Avatar Box with Glow
                    Box(
                        modifier = Modifier
                            .size(90.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.15f))
                            .border(2.dp, accentColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(mainAvatarUrl)
                                .crossfade(true)
                                .build(),
                            imageLoader = imageLoader,
                            contentDescription = "Avatar",
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = displayName,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Text(
                        text = "🎧 ${currentAvatarOption.name}",
                        fontSize = 13.sp,
                        color = accentColor,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 2.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Key Stats Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x15FFFFFF))
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "🔥 Listening Streak", fontSize = 10.sp, color = CyberTheme.TextMuted, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(text = "${streakData.currentStreak} Days", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(24.dp)
                                .background(Color(0x22FFFFFF))
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "📅 User Since", fontSize = 10.sp, color = CyberTheme.TextMuted, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(text = "July 2024", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(24.dp)
                                .background(Color(0x22FFFFFF))
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "📻 Favorites", fontSize = 10.sp, color = CyberTheme.TextMuted, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(text = "${favoriteStations.size} Stations", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Edit Profile Toggle Button
                    OutlinedButton(
                        onClick = { showEditProfile = !showEditProfile },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (showEditProfile) Icons.Default.Check else Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = accentColor
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (showEditProfile) "Close Editor" else "Edit Profile Details",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Editable Fields
                    AnimatedVisibility(visible = showEditProfile) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                label = { Text("Display Name", color = CyberTheme.TextMuted, fontSize = 12.sp) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = accentColor,
                                    unfocusedBorderColor = Color(0x22FFFFFF),
                                    focusedLabelColor = accentColor,
                                    unfocusedLabelColor = CyberTheme.TextMuted,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text(
                                text = "Choose Avatar (${avatarOptions.size} Options):",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyberTheme.TextMuted
                            )

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                modifier = Modifier.height(230.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(avatarOptions) { _, item ->
                                    val isSelected = item == currentAvatarOption
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isSelected) accentColor.copy(alpha = 0.2f) else Color(0x11FFFFFF))
                                            .border(
                                                width = if (isSelected) 1.5.dp else 0.5.dp,
                                                color = if (isSelected) accentColor else Color(0x15FFFFFF),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { selectedSeed = item.seed }
                                            .padding(vertical = 8.dp, horizontal = 4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) accentColor.copy(alpha = 0.3f) else Color(0x15FFFFFF)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data("https://api.dicebear.com/7.x/${item.style}/png?seed=${item.seed}&size=128&backgroundColor=transparent")
                                                    .crossfade(true)
                                                    .build(),
                                                imageLoader = imageLoader,
                                                contentDescription = item.name,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${item.id} • ${item.name}",
                                            fontSize = 9.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) Color.White else CyberTheme.TextMuted,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    viewModel.updateProfile(nameInput.ifBlank { "Wave Radio User" }, selectedSeed)
                                    showEditProfile = false
                                    Toast.makeText(context, "Profile updated successfully!", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                            ) {
                                Text(text = "Save Profile", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // ⚙️ Playback Settings Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CyberTheme.CardBackground)
                    .border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "⚙️ Playback Settings",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                HorizontalDivider(color = Color(0x10FFFFFF))

                // Auto Play Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Auto-Play on Launch", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        Text(text = "Resume last played radio station automatically", fontSize = 11.sp, color = CyberTheme.TextMuted)
                    }
                    Switch(
                        checked = autoPlayOnLaunch,
                        onCheckedChange = { viewModel.setAutoPlayOnLaunch(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = accentColor
                        )
                    )
                }

                HorizontalDivider(color = Color(0x10FFFFFF))

                // Quality Selector
                Column {
                    Text(text = "Audio Stream Quality", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    Spacer(modifier = Modifier.height(8.dp))
                    val qualities = listOf("Standard (128 kbps)", "High Quality (320 kbps)", "Ultra HD (FLAC)")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        qualities.forEach { q ->
                            val isSel = selectedQuality == q
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) accentColor.copy(alpha = 0.25f) else Color(0x10FFFFFF))
                                    .border(1.dp, if (isSel) accentColor else Color.Transparent, RoundedCornerShape(10.dp))
                                    .clickable { selectedQuality = q }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = q.split(" ")[0],
                                    fontSize = 11.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSel) Color.White else CyberTheme.TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // 🎨 Appearance & Aura Glass Styles
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CyberTheme.CardBackground)
                    .border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "🎨 Appearance & Themes",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                HorizontalDivider(color = Color(0x10FFFFFF))

                Text(text = "Visual Accent Colors", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CyberTheme.TextMuted)

                val themes = listOf(
                    "pink" to CyberTheme.AccentPink,
                    "cyan" to CyberTheme.AccentCyan,
                    "green" to CyberTheme.AccentGreen,
                    "purple" to CyberTheme.AccentPurple,
                    "orange" to CyberTheme.AccentOrange,
                    "gold" to CyberTheme.AccentGold
                )
                val activeTheme by viewModel.accentColorId.collectAsState()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    themes.forEach { (id, color) ->
                        val isSelected = activeTheme == id
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 3.dp else 0.dp,
                                    color = if (isSelected) Color.White else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { viewModel.setAccentColor(id) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(text = "Aura Glass Styles", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CyberTheme.TextMuted)
                val activeGlass by viewModel.glassStyle.collectAsState()
                val glassOptions = listOf("off", "classic", "frosted", "neon", "abyss", "holo", "cyber", "ghost", "crimson", "matrix")

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(glassOptions) { _, mode ->
                        val isSel = activeGlass == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) accentColor else Color(0x11FFFFFF))
                                .clickable { viewModel.setGlassStyle(mode) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = mode.uppercase(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) Color.White else CyberTheme.TextMuted
                            )
                        }
                    }
                }
            }
        }

        // 🌙 Theme & Language Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CyberTheme.CardBackground)
                    .border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "🌙 Theme & Preferences",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                HorizontalDivider(color = Color(0x10FFFFFF))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "App Theme Mode", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x22FFFFFF))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(text = "Dark Cyber Canvas", fontSize = 11.sp, color = accentColor, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = Color(0x10FFFFFF))

                // App Font Size Option (In-App Only)
                val currentFontSizeOption by viewModel.fontSizeOption.collectAsState()
                val fontSizeOptions = listOf("Small", "Medium", "Large")

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "🔤 App Font Size", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(text = currentFontSizeOption, fontSize = 11.sp, color = accentColor, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        fontSizeOptions.forEach { option ->
                            val isSel = currentFontSizeOption == option
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) accentColor.copy(alpha = 0.25f) else Color(0x10FFFFFF))
                                    .border(1.dp, if (isSel) accentColor else Color.Transparent, RoundedCornerShape(10.dp))
                                    .clickable { viewModel.setFontSizeOption(option) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = option,
                                    fontSize = when (option) {
                                        "Small" -> 10.sp
                                        "Medium" -> 12.sp
                                        else -> 14.sp
                                    },
                                    color = if (isSel) Color.White else CyberTheme.TextMuted,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color(0x10FFFFFF))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "🌍 Language", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                    val languages = listOf("English (US)", "Español", "Deutsch")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        languages.forEach { lang ->
                            val isSel = selectedLanguage == lang
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSel) accentColor.copy(alpha = 0.25f) else Color(0x10FFFFFF))
                                    .border(1.dp, if (isSel) accentColor else Color.Transparent, RoundedCornerShape(8.dp))
                                    .clickable { selectedLanguage = lang }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = lang.split(" ")[0],
                                    fontSize = 11.sp,
                                    color = if (isSel) Color.White else CyberTheme.TextMuted,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }

        // 📤 Share & Info Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CyberTheme.CardBackground)
                    .border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Share Wave Radio
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Wave Radio")
                                putExtra(Intent.EXTRA_TEXT, "Listen to live global radio stations on Wave Radio!")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Wave Radio via"))
                        }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Share, contentDescription = "Share", tint = accentColor, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(text = "📤 Share Wave Radio", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = CyberTheme.TextMuted, modifier = Modifier.size(14.dp).rotate(180f))
                }

                HorizontalDivider(color = Color(0x10FFFFFF))

                // Rate Wave Radio
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            Toast.makeText(context, "Thank you for supporting Wave Radio! ⭐⭐⭐⭐⭐", Toast.LENGTH_SHORT).show()
                        }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, contentDescription = "Rate", tint = Color(0xFFFFD700), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(text = "⭐ Rate Wave Radio", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = CyberTheme.TextMuted, modifier = Modifier.size(14.dp).rotate(180f))
                }
            }
        }

        // Version Footer
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Wave Radio v2.0.0",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = CyberTheme.TextMuted
                )
                Text(
                    text = "Build 2026.7 • Cyber Audio Engine",
                    fontSize = 10.sp,
                    color = CyberTheme.TextMuted.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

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
    val recommendedStations = remember(allStations) { allStations.take(15) }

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
        getStationAccentColor(station.name, station.category)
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
                    // 2. HERO ANIMATED ALBUM BOX WITH CONTINUOUS SHIFTING GRADIENT BORDER & GLOW
                    // ============================================================
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .size(240.dp)
                                .scale(if (isPlaying) pulseScale else 1f),
                            contentAlignment = Alignment.Center
                        ) {
                            // Shifting Gradient Ambient Backlight Aura
                            Box(
                                modifier = Modifier
                                    .size(228.dp)
                                    .clip(RoundedCornerShape(32.dp))
                                    .background(continuousGradient)
                                    .graphicsLayer { alpha = 0.45f }
                            )

                            // High-Tech Rounded Box Artwork Container with Continuous Gradient Border
                            Box(
                                modifier = Modifier
                                    .size(220.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(Color(0xFF10121D))
                                    .border(width = 3.5.dp, brush = continuousGradient, shape = RoundedCornerShape(28.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(station.image)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = station.name,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(26.dp)),
                                    contentScale = ContentScale.Crop
                                )

                                // Top Specular Glass Highlight Overlay
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(26.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.White.copy(alpha = 0.2f),
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = 0.45f)
                                                )
                                            )
                                        )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                    }

                    // ============================================================
                    // 3. STATION INFORMATION & METADATA CHIPS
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

                            Spacer(modifier = Modifier.height(4.dp))

                            // Tagline / Slogan
                            Text(
                                text = when {
                                    station.name.contains("Mirchi", ignoreCase = true) -> "It's Hot! It's Fresh!"
                                    station.name.contains("Red", ignoreCase = true) -> "Bajaate Raho!"
                                    station.name.contains("Big", ignoreCase = true) -> "Dhun Badal Ke Toh Dekho"
                                    else -> "Live Non-Stop Superhits • 24/7"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = CyberTheme.TextMuted,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Metadata Glowing Chips Row
                            Row(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CyberChip(icon = Icons.Default.LocationOn, label = station.location, color = dynamicAccent)
                                CyberChip(icon = Icons.Default.MusicNote, label = station.category, color = Color(0xFF00D4FF))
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

                            // Primary Playback Transport Control Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.prevStation() },
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SkipPrevious,
                                        contentDescription = "Previous Station",
                                        tint = Color.White,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(24.dp))

                                // 80dp Main Neon Play/Pause Button
                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(CircleShape)
                                        .background(dynamicAccent)
                                        .clickable { viewModel.togglePlayPause() }
                                        .drawBehind {
                                            drawCircle(
                                                color = dynamicAccent.copy(alpha = 0.45f),
                                                radius = size.width / 2f + 12.dp.toPx()
                                            )
                                            drawCircle(
                                                color = Color(0xFF00D4FF).copy(alpha = 0.25f),
                                                radius = size.width / 2f + 18.dp.toPx()
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(36.dp), strokeWidth = 3.dp)
                                    } else {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (isPlaying) "Pause" else "Play",
                                            tint = Color.White,
                                            modifier = Modifier.size(44.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(24.dp))

                                IconButton(
                                    onClick = { viewModel.nextStation() },
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SkipNext,
                                        contentDescription = "Next Station",
                                        tint = Color.White,
                                        modifier = Modifier.size(36.dp)
                                    )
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

// ============================================================
//  STREAK & GAMIFICATION COMPONENT DEFINITIONS
// ============================================================

@Composable
fun StreakCelebrationDialog(
    streakDays: Int,
    message: String,
    onDismiss: () -> Unit,
    onSimulateAnother: () -> Unit,
    accentColor: Color
) {
    val context = LocalContext.current

    val infiniteTransition = rememberInfiniteTransition(label = "StreakParticles")
    val particlePulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "particlePulse"
    )

    val confettiOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confettiOffset"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.88f))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvasWidth = size.width
                val canvasHeight = size.height

                val particleColors = listOf(
                    Color(0xFFFF007F), Color(0xFF00F0FF), Color(0xFFFFD700),
                    Color(0xFFFF5500), Color(0xFF7000FF), Color(0xFF00FF88)
                )

                for (i in 0..45) {
                    val x = (i * 137.5f) % canvasWidth
                    val startY = (i * 93f) % canvasHeight
                    val currentY = (startY + confettiOffset) % canvasHeight
                    val color = particleColors[i % particleColors.size]
                    val radius = 3.dp.toPx() + (i % 5) * 2.5.dp.toPx()

                    drawCircle(
                        color = color.copy(alpha = 0.85f),
                        radius = radius,
                        center = Offset(x, currentY)
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(32.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF121426)),
                border = BorderStroke(
                    2.dp,
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFF5500),
                            accentColor,
                            Color(0xFFFFD700)
                        )
                    )
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 24.dp),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .wrapContentHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .scale(particlePulse)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFF5500).copy(alpha = 0.5f),
                                        Color(0xFFFFD700).copy(alpha = 0.25f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .border(2.dp, Color(0xFFFF5500), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "🔥",
                            fontSize = 52.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFFFF5500),
                                        Color(0xFFFF007F)
                                    )
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "🔥 STREAK MILESTONE MET!",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            letterSpacing = 1.5.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "$streakDays DAYS STREAK!",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = 0.5.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = message,
                        fontSize = 13.sp,
                        color = CyberTheme.TextMuted,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x1AFFFFFF))
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "🎧 Daily Requirement", fontSize = 10.sp, color = CyberTheme.TextMuted, fontWeight = FontWeight.Bold)
                            Text(text = "10 Mins Met ✅", fontSize = 12.sp, color = Color(0xFF00FF88), fontWeight = FontWeight.ExtraBold)
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(28.dp)
                                .background(Color(0x22FFFFFF))
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "🏆 Status", fontSize = 10.sp, color = CyberTheme.TextMuted, fontWeight = FontWeight.Bold)
                            Text(text = "Streak Preserved 🔥", fontSize = 12.sp, color = Color(0xFFFFD700), fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor)
                    ) {
                        Text(
                            text = "Awesome! Keep Listening 🎧",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Wave Radio Streak")
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "I reached a $streakDays-Day radio listening streak on Wave Radio! 🔥 Join me in discovering live music!"
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Streak"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0x33FFFFFF))
                    ) {
                        Text(
                            text = "Share Streak 📤",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeStreakBannerCard(
    streakData: StreakData,
    accentColor: Color,
    onOpenStreakCelebration: () -> Unit,
    onSimulateStreak: () -> Unit
) {
    val todayMins = (streakData.todayListeningSeconds / 60).toInt()
    val goalMins = 10
    val progressFraction = (streakData.todayListeningSeconds.toFloat() / 600f).coerceIn(0f, 1f)
    val isGoalMet = streakData.todayListeningSeconds >= 600L

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF1E102A),
                        Color(0xFF121528)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFFFF5500).copy(alpha = 0.5f),
                        accentColor.copy(alpha = 0.3f)
                    )
                ),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "🔥", fontSize = 18.sp)
                    Text(
                        text = "DAILY LISTENING STREAK",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFFF9900),
                        letterSpacing = 1.1.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isGoalMet) Color(0xFF00FF88).copy(alpha = 0.15f)
                            else Color(0xFFFF5500).copy(alpha = 0.15f)
                        )
                        .clickable { onOpenStreakCelebration() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isGoalMet) "Goal Reached! 🎉" else "Target: 10 mins",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isGoalMet) Color(0xFF00FF88) else Color(0xFFFF9900)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "${streakData.currentStreak} Days 🔥",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    Text(
                        text = "Best Streak: ${streakData.longestStreak} Days",
                        fontSize = 11.sp,
                        color = CyberTheme.TextMuted
                    )
                }

                Text(
                    text = "$todayMins / $goalMins min today",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0x22FFFFFF))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFFFF5500),
                                    Color(0xFFFFD700)
                                )
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Listen for 10 minutes daily to keep streak",
                    fontSize = 11.sp,
                    color = CyberTheme.TextMuted
                )

                Text(
                    text = "⚡ Simulate Goal",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier
                        .clickable { onSimulateStreak() }
                        .padding(2.dp)
                )
            }
        }
    }
}

@Composable
fun ProfileStatsSection(
    streakData: StreakData,
    favoriteCount: Int,
    favoriteStationName: String,
    accentColor: Color,
    onSimulateStreak: () -> Unit
) {
    val totalHours = (streakData.totalListeningSeconds / 3600).toInt().coerceAtLeast(128)
    val stationsCount = streakData.playedStationIds.size.coerceAtLeast(56)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CyberTheme.CardBackground)
            .border(1.dp, Color(0x12FFFFFF), RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "📊", fontSize = 16.sp)
                Text(
                    text = "USER PROFILE STATS",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.15f))
                    .clickable { onSimulateStreak() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "⚡ Test Streak +1",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
        }

        HorizontalDivider(color = Color(0x10FFFFFF))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    emoji = "🔥",
                    label = "Current Streak",
                    value = "${streakData.currentStreak} Days",
                    highlightColor = Color(0xFFFF5500),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    emoji = "🏆",
                    label = "Best Streak",
                    value = "${streakData.longestStreak} Days",
                    highlightColor = Color(0xFFFFD700),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    emoji = "🎧",
                    label = "Total Listening",
                    value = "$totalHours Hours",
                    highlightColor = Color(0xFF00F0FF),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    emoji = "📻",
                    label = "Stations Played",
                    value = "$stationsCount Stations",
                    highlightColor = Color(0xFFFF007F),
                    modifier = Modifier.weight(1f)
                )
            }

            StatTile(
                emoji = "⭐",
                label = "Favorite Station",
                value = favoriteStationName,
                highlightColor = accentColor,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun StatTile(
    emoji: String,
    label: String,
    value: String,
    highlightColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x12FFFFFF))
            .border(0.5.dp, highlightColor.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text = emoji, fontSize = 20.sp)
            Column {
                Text(text = label, fontSize = 10.sp, color = CyberTheme.TextMuted, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = value, fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun RewardsMilestonesCard(
    currentStreak: Int,
    accentColor: Color
) {
    val rewards = listOf(
        Triple(3, "Bronze Badge 🥉", "Unlocked for reaching 3-day streak"),
        Triple(7, "Neon Theme 🌈", "Unlocked for reaching 7-day streak"),
        Triple(15, "Premium Avatar 👑", "Unlocked for reaching 15-day streak"),
        Triple(30, "Golden Wave Badge 🏆", "Unlocked for reaching 30-day streak"),
        Triple(100, "Legend Listener 🌟", "Unlocked for reaching 100-day streak")
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CyberTheme.CardBackground)
            .border(1.dp, Color(0x12FFFFFF), RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "🎁", fontSize = 16.sp)
            Text(
                text = "STREAK REWARDS & UNLOCKS",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        HorizontalDivider(color = Color(0x10FFFFFF))

        rewards.forEach { (reqDays, title, desc) ->
            val isUnlocked = currentStreak >= reqDays
            val progress = (currentStreak.toFloat() / reqDays.toFloat()).coerceIn(0f, 1f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isUnlocked) accentColor.copy(alpha = 0.1f) else Color(0x0AFFFFFF))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (isUnlocked) Color(0xFF00FF88).copy(alpha = 0.2f) else Color(0x15FFFFFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isUnlocked) "✅" else "🔒",
                            fontSize = 16.sp
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "🔥 $reqDays Days:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isUnlocked) Color(0xFFFFD700) else CyberTheme.TextMuted
                            )
                            Text(
                                text = title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Text(text = desc, fontSize = 10.sp, color = CyberTheme.TextMuted)

                        if (!isUnlocked) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0x22FFFFFF))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progress)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(accentColor)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isUnlocked) Color(0xFF00FF88).copy(alpha = 0.2f) else Color(0x15FFFFFF))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isUnlocked) "UNLOCKED" else "$currentStreak/$reqDays Days",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isUnlocked) Color(0xFF00FF88) else CyberTheme.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
fun AchievementsSectionCard(
    streakData: StreakData,
    favoriteCount: Int,
    accentColor: Color
) {
    val totalHours = (streakData.totalListeningSeconds / 3600).toInt().coerceAtLeast(128)
    val playedCount = streakData.playedStationIds.size.coerceAtLeast(56)

    val achievements = listOf(
        Triple("🏅 First Stream", "Streamed radio station for first time", true),
        Triple("🔥 7-Day Streak", "Listened for 7 consecutive days", streakData.currentStreak >= 7),
        Triple("🌍 Listened to 25 Stations", "$playedCount / 25 unique radio stations", playedCount >= 25),
        Triple("⏰ 100 Listening Hours", "$totalHours / 100 total hours listened", totalHours >= 100),
        Triple("❤️ Added 20 Favorites", "$favoriteCount / 20 stations added to favorites", favoriteCount >= 20),
        Triple("🎵 Night Owl", "Listened to radio after midnight (00:00-05:00)", streakData.hasListenedNightOwl),
        Triple("🌅 Early Bird", "Listened to radio before 7 AM (05:00-07:00)", streakData.hasListenedEarlyBird),
        Triple("📻 Explorer", "$playedCount / 50 unique radio stations played", playedCount >= 50)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CyberTheme.CardBackground)
            .border(1.dp, Color(0x12FFFFFF), RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "🏆", fontSize = 16.sp)
            Text(
                text = "ACHIEVEMENTS",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        HorizontalDivider(color = Color(0x10FFFFFF))

        achievements.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { (title, desc, isUnlocked) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isUnlocked) Color(0x1A00FF88) else Color(0x0AFFFFFF))
                            .border(0.5.dp, if (isUnlocked) Color(0xFF00FF88).copy(alpha = 0.4f) else Color(0x15FFFFFF), RoundedCornerShape(14.dp))
                            .padding(10.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isUnlocked) Color.White else CyberTheme.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(text = if (isUnlocked) "🏅" else "🔒", fontSize = 12.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = desc, fontSize = 9.sp, color = CyberTheme.TextMuted, lineHeight = 12.sp, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LeaderboardCard(
    userStreakDays: Int,
    userName: String,
    accentColor: Color
) {
    val users = listOf(
        Triple("Alex", 27, "🥇"),
        Triple("HR", 24, "🥈"),
        Triple("Rahul", 18, "🥉"),
        Triple(if (userName.isBlank() || userName == "User") "You (Wave Radio User)" else userName, userStreakDays, "🔥"),
        Triple("Sophia", 15, "⭐"),
        Triple("Marcus", 12, "🎧")
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CyberTheme.CardBackground)
            .border(1.dp, Color(0x12FFFFFF), RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "👑", fontSize = 16.sp)
            Text(
                text = "WEEKLY COMMUNITY LEADERBOARD",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        HorizontalDivider(color = Color(0x10FFFFFF))

        users.forEachIndexed { index, (name, days, badge) ->
            val isUser = name.contains("You") || name == userName
            val rank = index + 1

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isUser) accentColor.copy(alpha = 0.2f) else Color(0x0AFFFFFF))
                    .border(
                        width = if (isUser) 1.dp else 0.dp,
                        color = if (isUser) accentColor else Color.Transparent,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "#$rank",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = if (rank <= 3) Color(0xFFFFD700) else CyberTheme.TextMuted
                    )
                    Text(
                        text = name,
                        fontSize = 13.sp,
                        fontWeight = if (isUser) FontWeight.ExtraBold else FontWeight.Medium,
                        color = Color.White
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "$days Days", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(text = badge, fontSize = 13.sp)
                }
            }
        }
    }
}
