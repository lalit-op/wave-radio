package com.example.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.Station
import com.example.playback.PlaybackMode
import com.example.playback.WavePlaybackState
import com.example.ui.theme.CyberTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom Compose Shape that forms a regular pointy-topped or flat-topped hexagon.
 */
class HexagonShape(private val pointyTop: Boolean = true) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path().apply {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val radius = minOf(cx, cy)
            val offsetAngle = if (pointyTop) -30.0 else 0.0

            for (i in 0 until 6) {
                val angleRad = Math.toRadians(i * 60.0 + offsetAngle)
                val x = cx + radius * cos(angleRad).toFloat()
                val y = cy + radius * sin(angleRad).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Hexagonal button with interactive ripple, dark glass fill, and subtle border stroke.
 */
@Composable
fun HexagonalControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    isPrimary: Boolean = false,
    isLoading: Boolean = false,
    borderBrush: Brush? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hexShape = remember { HexagonShape(pointyTop = true) }

    val defaultBg = if (isPrimary) {
        Brush.linearGradient(
            listOf(
                CyberTheme.WaveOrange,
                CyberTheme.WavePink
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color(0x33222638),
                Color(0x1F141724)
            )
        )
    }

    val finalBorderBrush = borderBrush ?: if (isPrimary) {
        Brush.linearGradient(
            listOf(
                CyberTheme.WaveOrange.copy(alpha = 0.9f),
                CyberTheme.WavePink.copy(alpha = 0.9f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color(0x55FFFFFF),
                Color(0x22FFFFFF)
            )
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(hexShape)
            .background(defaultBg)
            .border(
                width = if (isPrimary) 1.5.dp else 1.dp,
                brush = finalBorderBrush,
                shape = hexShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(bounded = true, color = Color.White),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.size(iconSize),
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Animated audio waveform equalizer with subtle gradient (orange to pink/purple).
 */
@Composable
fun AnimatedAudioWaveform(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 7,
    maxBarHeight: Dp = 22.dp,
    barWidth: Dp = 3.dp,
    barSpacing: Dp = 3.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveform_anim")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveform_phase"
    )

    val waveformGradient = remember {
        Brush.verticalGradient(
            colors = listOf(
                CyberTheme.WaveOrange,
                CyberTheme.WavePink,
                CyberTheme.WavePurple
            )
        )
    }

    Canvas(
        modifier = modifier
            .height(maxBarHeight)
            .width((barWidth + barSpacing) * barCount)
    ) {
        val wPx = barWidth.toPx()
        val spacingPx = barSpacing.toPx()
        val maxHPx = size.height

        for (i in 0 until barCount) {
            val fraction = if (isPlaying) {
                val wave = sin(phase + i * 0.9f)
                val normalized = ((wave + 1f) / 2f)
                0.25f + normalized * 0.75f
            } else {
                0.2f
            }

            val barH = (maxHPx * fraction).coerceIn(4f, maxHPx)
            val left = i * (wPx + spacingPx)
            val top = (maxHPx - barH) / 2f

            drawRoundRect(
                brush = waveformGradient,
                topLeft = Offset(left, top),
                size = Size(wPx, barH),
                cornerRadius = CornerRadius(wPx / 2f, wPx / 2f)
            )
        }
    }
}

/**
 * Compact Floating In-App Glassmorphism Media Player Card.
 * Displayed when a station is selected across all app screens above bottom navigation.
 */
@Composable
fun CompactGlassMediaPlayerCard(
    station: Station?,
    isPlaying: Boolean,
    isLoading: Boolean,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClickCard: () -> Unit,
    modifier: Modifier = Modifier,
    playbackState: WavePlaybackState = when {
        isPlaying -> WavePlaybackState.PLAYING
        isLoading -> WavePlaybackState.BUFFERING
        else -> WavePlaybackState.IDLE
    },
    onRetry: () -> Unit = onPlayPause,
    reduceAnimations: Boolean = false,
    webMetadataTitle: String = "",
    webMetadataArtist: String = "",
    webMetadataArtwork: String = "",
    isWebMode: Boolean = false
) {
    val edgeAngle = if (reduceAnimations) {
        0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "edge_lighting_transition")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "edge_lighting_angle"
        ).value
    }

    val ringPulse = if (reduceAnimations) {
        0.95f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "ring_pulse_transition")
        infiniteTransition.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ring_pulse"
        ).value
    }

    val isFailure = !isWebMode && playbackState.isRecoverableFailure
    val isConnectingOrBuffering = !isWebMode && (isLoading || playbackState.isLoadingOrRecovering)
    val effectiveIsPlaying = if (isWebMode) isPlaying else (isPlaying && playbackState == WavePlaybackState.PLAYING)

    val statusBadgeText = when {
        isWebMode && effectiveIsPlaying -> "WEB LIVE"
        isWebMode -> "PAUSED"
        playbackState == WavePlaybackState.PLAYING -> "LIVE"
        playbackState == WavePlaybackState.SWITCHING_STATION -> "SWITCHING"
        playbackState == WavePlaybackState.CONNECTING -> "CONNECTING"
        playbackState == WavePlaybackState.BUFFERING -> "BUFFERING"
        playbackState == WavePlaybackState.RECONNECTING -> "RECONNECTING"
        playbackState == WavePlaybackState.STATION_UNAVAILABLE -> "UNAVAILABLE"
        playbackState == WavePlaybackState.NETWORK_UNAVAILABLE -> "NO INTERNET"
        playbackState == WavePlaybackState.PLAYBACK_FAILED -> "FAILED"
        playbackState == WavePlaybackState.PAUSED -> "PAUSED"
        else -> if (effectiveIsPlaying) "LIVE" else "READY"
    }

    val statusDotColor = when {
        effectiveIsPlaying -> Color(0xFF00E676)
        isFailure -> Color(0xFFFF5252)
        isConnectingOrBuffering -> CyberTheme.WaveOrange
        else -> Color(0x88FFFFFF)
    }

    val cardShape = remember { RoundedCornerShape(22.dp) }
    val displayTitle = if (isWebMode && webMetadataTitle.isNotBlank()) {
        webMetadataTitle
    } else {
        station?.name?.ifBlank { "Wave Radio" } ?: "Wave Radio"
    }

    val displaySubtitle = when {
        isWebMode && webMetadataArtist.isNotBlank() -> webMetadataArtist
        isFailure -> "Tap retry or skip station"
        else -> station?.category?.ifBlank { station.slogan.ifBlank { "Live Radio" } } ?: "Live Radio"
    }

    val displayLogo = if (isWebMode && webMetadataArtwork.isNotBlank()) {
        webMetadataArtwork
    } else {
        station?.logo ?: ""
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .testTag("mini_player_card")
            .shadow(
                elevation = 12.dp,
                shape = cardShape,
                ambientColor = Color(0x66000000),
                spotColor = if (isFailure) Color(0x33FF5252) else Color(0x33FF7A00)
            )
            .drawWithCache {
                val strokeWidth = 1.8.dp.toPx()
                val sweepColors = if (isFailure) {
                    listOf(
                        Color(0xFFFF5252),
                        CyberTheme.WaveOrange,
                        Color(0xFFFF5252)
                    )
                } else {
                    listOf(
                        CyberTheme.WaveOrange,
                        CyberTheme.WavePink,
                        CyberTheme.WavePurple,
                        CyberTheme.WaveBlue,
                        CyberTheme.WaveOrange
                    )
                }
                val matrix = androidx.compose.ui.graphics.Matrix()
                matrix.reset()
                matrix.rotateZ(edgeAngle)

                val sweep = Brush.sweepGradient(
                    colors = sweepColors,
                    center = Offset(size.width / 2f, size.height / 2f)
                )

                onDrawWithContent {
                    drawContent()
                    drawRoundRect(
                        brush = sweep,
                        style = Stroke(width = strokeWidth),
                        cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx())
                    )
                }
            }
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xF5121524),
                        Color(0xF5090B14)
                    )
                )
            )
            .clickable(onClick = onClickCard)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Circular Station Artwork with Live Ring
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 2.dp.toPx()
                    val ringRadius = (size.minDimension / 2f) - (strokeW / 2f)

                    val ringColor = when {
                        effectiveIsPlaying -> CyberTheme.WaveOrange.copy(alpha = 0.85f * ringPulse)
                        isFailure -> Color(0xAAFF5252)
                        else -> Color(0x33FFFFFF)
                    }

                    drawCircle(
                        color = ringColor,
                        radius = ringRadius,
                        style = Stroke(width = strokeW)
                    )

                    if (effectiveIsPlaying) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                listOf(
                                    Color(0xFFFF7A00),
                                    Color(0xFFFF2E93),
                                    Color(0x00FF2E93)
                                )
                            ),
                            radius = ringRadius,
                            style = Stroke(width = strokeW * 1.4f)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF151828)),
                    contentAlignment = Alignment.Center
                ) {
                    if (station != null && !isWebMode) {
                        StationLogoImage(
                            station = station,
                            thumbnailSizeDp = 40.dp,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (displayLogo.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(displayLogo)
                                .crossfade(true)
                                .build(),
                            contentDescription = displayTitle,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Radio,
                            contentDescription = null,
                            tint = Color(0xFFFF7A00),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // 2. Station Name & Honest Live/Failure Status
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Text(
                        text = statusBadgeText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.7.sp,
                        color = statusDotColor,
                        maxLines = 1
                    )
                    Text(
                        text = "•",
                        fontSize = 9.sp,
                        color = Color(0x55FFFFFF)
                    )
                    Text(
                        text = displaySubtitle,
                        fontSize = 10.sp,
                        color = if (isFailure) Color(0xFFFFAB91) else Color(0xBBFFFFFF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = displayTitle,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 3. Audio Waveform (only active when actually playing & animations enabled)
            if (!reduceAnimations && !isFailure) {
                AnimatedAudioWaveform(
                    isPlaying = effectiveIsPlaying,
                    modifier = Modifier.padding(end = 8.dp),
                    barCount = 5,
                    maxBarHeight = 16.dp,
                    barWidth = 2.5.dp,
                    barSpacing = 2.dp
                )
            }

            // 4. Transport Controls (Previous, Play/Pause/Retry, Next)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HexagonalControlButton(
                    icon = Icons.Default.SkipPrevious,
                    contentDescription = "Previous Station",
                    onClick = onPrev,
                    modifier = Modifier.testTag("mini_player_prev"),
                    size = 34.dp,
                    iconSize = 17.dp,
                    isPrimary = false
                )

                HexagonalControlButton(
                    icon = when {
                        isFailure -> Icons.Default.Refresh
                        effectiveIsPlaying -> Icons.Default.Pause
                        else -> Icons.Default.PlayArrow
                    },
                    contentDescription = when {
                        isFailure -> "Retry Station"
                        effectiveIsPlaying -> "Pause"
                        else -> "Play"
                    },
                    onClick = if (isFailure) onRetry else onPlayPause,
                    modifier = Modifier.testTag("mini_player_play_pause"),
                    size = 42.dp,
                    iconSize = 22.dp,
                    isPrimary = true,
                    isLoading = isConnectingOrBuffering
                )

                HexagonalControlButton(
                    icon = Icons.Default.SkipNext,
                    contentDescription = "Next Station",
                    onClick = onNext,
                    modifier = Modifier.testTag("mini_player_next"),
                    size = 34.dp,
                    iconSize = 17.dp,
                    isPrimary = false
                )
            }
        }
    }
}

/**
 * Expanded Hero Glassmorphism Media Card for the Player Screen and Home Screen banner.
 */
@Composable
fun ExpandedGlassMediaCard(
    station: Station?,
    isPlaying: Boolean,
    isLoading: Boolean,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenFullPlayer: (() -> Unit)? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "expanded_edge_transition")
    val edgeAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "expanded_edge_angle"
    )

    val ringPulse by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "expanded_ring_pulse"
    )

    val cardShape = remember { RoundedCornerShape(28.dp) }
    val title = station?.name?.ifBlank { "Vividh Bharati (विविध भारती)" } ?: "Vividh Bharati (विविध भारती)"
    val subtitle = station?.slogan?.ifBlank { station.category.ifBlank { "All India Radio (AIR)" } } ?: "All India Radio (AIR)"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = cardShape,
                ambientColor = Color(0x66000000),
                spotColor = Color(0x44FF7A00)
            )
            // Animated Gradient Edge-Lighting Outer Stroke
            .drawWithCache {
                val strokeWidth = 2.5.dp.toPx()
                val sweepColors = listOf(
                    Color(0xFFFF7A00),
                    Color(0xFFFF2E93),
                    Color(0xFF8A2BE2),
                    Color(0xFF00B4D8),
                    Color(0xFFFF7A00)
                )
                val sweep = Brush.sweepGradient(
                    colors = sweepColors,
                    center = Offset(size.width / 2f, size.height / 2f)
                )

                onDrawWithContent {
                    drawContent()
                    drawRoundRect(
                        brush = sweep,
                        style = Stroke(width = strokeWidth),
                        cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx())
                    )
                }
            }
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xF5111322),
                        Color(0xF50A0B13)
                    )
                )
            )
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar: Live Broadcast pill + Audio Waveform
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Live broadcast badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0x22FF1744))
                        .border(1.dp, Color(0x55FF1744), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isPlaying) Color(0xFFFF1744) else Color(0x66FF1744))
                    )
                    Text(
                        text = "LIVE RADIO",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = Color(0xFFFF3D00)
                    )
                }

                // Audio Waveform
                AnimatedAudioWaveform(
                    isPlaying = isPlaying,
                    barCount = 9,
                    maxBarHeight = 22.dp,
                    barWidth = 3.dp,
                    barSpacing = 3.dp
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ============================================================
            // CIRCULAR PLAYBACK RING WITH CHANNEL LOGO
            // ============================================================
            Box(
                modifier = Modifier
                    .size(150.dp)
                    .clickable { onOpenFullPlayer?.invoke() },
                contentAlignment = Alignment.Center
            ) {
                // Concentric circular playback ring with accent glow
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 3.dp.toPx()
                    val ringRadius = (size.minDimension / 2f) - (strokeW / 2f)

                    // Base track
                    drawCircle(
                        color = Color(0x22FFFFFF),
                        radius = ringRadius,
                        style = Stroke(width = strokeW)
                    )

                    if (isPlaying) {
                        // Pulsing outer halo
                        drawCircle(
                            color = Color(0xFFFF7A00).copy(alpha = 0.25f * ringPulse),
                            radius = ringRadius + 4.dp.toPx(),
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // Rotating gradient playback ring
                        drawCircle(
                            brush = Brush.sweepGradient(
                                listOf(
                                    Color(0xFFFF7A00),
                                    Color(0xFFFF2E93),
                                    Color(0xFF8A2BE2),
                                    Color(0xFF00B4D8),
                                    Color(0xFFFF7A00)
                                )
                            ),
                            radius = ringRadius,
                            style = Stroke(width = strokeW * 1.3f)
                        )
                    }
                }

                // Circular artwork container
                Box(
                    modifier = Modifier
                        .size(126.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF141726)),
                    contentAlignment = Alignment.Center
                ) {
                    if (station != null) {
                        StationLogoImage(
                            station = station,
                            thumbnailSizeDp = 126.dp,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Radio,
                            contentDescription = null,
                            tint = Color(0xFFFF7A00),
                            modifier = Modifier.size(54.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Station Title & Subtitle
            Text(
                text = title,
                fontSize = 19.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = Color(0xBBFFFFFF),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ============================================================
            // HEXAGONAL PLAYBACK CONTROLS (Prev, Play/Pause, Next)
            // ============================================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Previous Station
                HexagonalControlButton(
                    icon = Icons.Default.SkipPrevious,
                    contentDescription = "Previous Station",
                    onClick = onPrev,
                    size = 46.dp,
                    iconSize = 24.dp,
                    isPrimary = false
                )

                Spacer(modifier = Modifier.width(22.dp))

                // Play / Pause Station (Primary, larger)
                HexagonalControlButton(
                    icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    onClick = onPlayPause,
                    size = 62.dp,
                    iconSize = 34.dp,
                    isPrimary = true,
                    isLoading = isLoading
                )

                Spacer(modifier = Modifier.width(22.dp))

                // Next Station
                HexagonalControlButton(
                    icon = Icons.Default.SkipNext,
                    contentDescription = "Next Station",
                    onClick = onNext,
                    size = 46.dp,
                    iconSize = 24.dp,
                    isPrimary = false
                )
            }
        }
    }
}
