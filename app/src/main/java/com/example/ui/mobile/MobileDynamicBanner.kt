package com.example.ui.mobile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.Station
import com.example.firebase.UserAuthState
import com.example.playback.WavePlaybackState
import com.example.ui.AnimationQualityTier
import com.example.ui.MainViewModel
import com.example.ui.StationLogoImage
import com.example.ui.rememberAnimationQualityTier
import kotlin.math.PI
import kotlin.math.sin

/**
 * Pure JVM-testable policy & color palette builder for the animated "Wave Radio" Home brand header.
 */
object BrandHeaderGradientPolicy {
    const val CYCLE_DURATION_MS = 9000

    fun shouldAnimateGradient(
        isVisible: Boolean,
        isLifecycleResumed: Boolean,
        qualityTier: AnimationQualityTier
    ): Boolean {
        if (!isVisible || !isLifecycleResumed) return false
        // Pause continuous gradient motion on Reduce Motion (STATIC) and Battery Saver / low-RAM (REDUCED)
        return qualityTier == AnimationQualityTier.FULL || qualityTier == AnimationQualityTier.BALANCED
    }

    /**
     * Builds a seamless 7-stop palette cycling through Purple, Lavender, Pink, Sky Blue, Cyan,
     * and Teal, closing with the starting color so TileMode.Repeated loops with zero seam.
     * Adapts luminance/contrast for light & dark themes and harmonizes subtly with the user's accent color.
     */
    fun buildGradientColors(
        isDarkTheme: Boolean,
        accentColor: Color
    ): List<Color> {
        val baseStops = if (isDarkTheme) {
            listOf(
                Color(0xFF9E70FF), // Purple
                Color(0xFFC0A2FF), // Lavender
                Color(0xFFF07BB8), // Pink
                Color(0xFF63BAFA), // Sky Blue
                Color(0xFF4CD6EA), // Cyan
                Color(0xFF3FD6BC)  // Teal
            )
        } else {
            listOf(
                Color(0xFF6D28D9), // Deep Purple
                Color(0xFF7E4CE0), // Rich Lavender
                Color(0xFFD63384), // Rose Pink
                Color(0xFF0284C7), // Sky Blue
                Color(0xFF0891B2), // Deep Cyan
                Color(0xFF0F8A7B)  // Deep Teal
            )
        }
        val blendWeight = if (isDarkTheme) 0.16f else 0.12f
        val harmonized = baseStops.mapIndexed { idx, color ->
            // Gently infuse the user's selected accent into alternating stops while keeping all 6 hues crisp
            if (idx % 2 == 0) lerp(color, accentColor, blendWeight) else color
        }
        return harmonized + harmonized.first()
    }
}

/**
 * Clean, logo-free Mobile Home Header.
 * Left: Bold, 31sp "Wave Radio" title aligned directly with screen content margin,
 *       rendered with a smooth continuously scrolling native gradient shader.
 * Right: Existing circular Firebase/Google profile picture or predefined avatar opening Profile & Settings.
 */
@Composable
fun MobileWaveHeader(
    userName: String,
    userAvatarSeed: String,
    authState: UserAuthState = UserAuthState.SignedOut,
    avatarPreference: UserAvatarPreference = UserAvatarPreference(),
    isVisible: Boolean = true,
    reduceAnimations: Boolean = false,
    isScrolling: Boolean = false,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMobilePalette.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("mobile_wave_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        AnimatedWaveRadioBrandTitle(
            isDarkTheme = palette.isDark,
            accentColor = palette.primaryAccent,
            isVisible = isVisible,
            reduceAnimations = reduceAnimations,
            isScrolling = isScrolling,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        )

        // Circular profile button (48dp accessible touch target) — preserved untouched
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClick = onProfileClick
                )
                .semantics { contentDescription = "Open profile and settings" }
                .testTag("mobile_header_profile_button"),
            contentAlignment = Alignment.Center
        ) {
            MobileUserAvatarCircle(
                userName = userName,
                userAvatarSeed = userAvatarSeed,
                authState = authState,
                avatarPreference = avatarPreference,
                sizeDp = 36
            )
        }
    }
}

/**
 * Isolated, lightweight animated gradient brand title:
 * - Uses native LinearGradientShader + cached Matrix translation in the draw phase so the Text
 *   composable never recomposes or re-measures during the 9-second left-to-right color cycle.
 * - Falls back to a static native TextStyle brush when hidden, backgrounded, or under Reduce Motion / Battery Saver.
 */
@Composable
private fun AnimatedWaveRadioBrandTitle(
    isDarkTheme: Boolean,
    accentColor: Color,
    isVisible: Boolean,
    reduceAnimations: Boolean,
    isScrolling: Boolean = false,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val qualityTier = rememberAnimationQualityTier(
        userReduceMotion = reduceAnimations,
        refreshKey = isLifecycleResumed,
        isScrolling = isScrolling
    )

    val shouldAnimate = BrandHeaderGradientPolicy.shouldAnimateGradient(
        isVisible = isVisible,
        isLifecycleResumed = isLifecycleResumed,
        qualityTier = qualityTier
    )

    val gradientColors = remember(isDarkTheme, accentColor) {
        BrandHeaderGradientPolicy.buildGradientColors(
            isDarkTheme = isDarkTheme,
            accentColor = accentColor
        )
    }

    val staticBrush = remember(gradientColors) {
        Brush.linearGradient(colors = gradientColors)
    }

    val baseTextStyle = remember {
        TextStyle(
            fontSize = 31.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.7).sp,
            lineHeight = 36.sp
        )
    }

    if (!shouldAnimate) {
        Text(
            text = "Wave Radio",
            style = baseTextStyle.copy(brush = staticBrush),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier.testTag("mobile_header_brand_title_static")
        )
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "wave_radio_brand_gradient")
    val phaseState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = BrandHeaderGradientPolicy.CYCLE_DURATION_MS,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "brand_gradient_phase"
    )

    // Draw-phase-only shader translation: Text itself is never recomposed on animation ticks
    Text(
        text = "Wave Radio",
        style = baseTextStyle,
        color = Color.White,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val spanPx = (size.width * 1.35f).coerceAtLeast(1f)
                val shader: Shader = LinearGradientShader(
                    from = Offset.Zero,
                    to = Offset(spanPx, 0f),
                    colors = gradientColors,
                    tileMode = TileMode.Repeated
                )
                val matrix = Matrix()
                val cachedBrush = object : ShaderBrush() {
                    override fun createShader(size: Size): Shader = shader
                }
                onDrawWithContent {
                    // Positive X translation moves the seamless repeating palette smoothly left -> right
                    val translateX = phaseState.value * spanPx
                    matrix.setTranslate(translateX, 0f)
                    shader.setLocalMatrix(matrix)
                    drawContent()
                    drawRect(
                        brush = cachedBrush,
                        blendMode = BlendMode.SrcIn
                    )
                }
            }
            .testTag("mobile_header_brand_title_animated")
    )
}

/**
 * Intelligent Dynamic Home Banner that morphs smoothly (400ms) in place:
 * - State A (no station selected): Dynamic Wave Atmosphere Welcome Panel with live 12h clock.
 * - State B (station selected): Integrated Active Radio Player with artwork-inspired subtle gradient,
 *   live indicator, favorite button, lightweight playback-state waveform, and clean playback controls.
 *   When State B is active, State A leaves composition so all ambient Canvas loops & tilt sensors pause.
 */
@Composable
fun IntelligentHomeBanner(
    currentStation: Station?,
    userName: String,
    isPlaying: Boolean,
    isLoading: Boolean,
    canExpandNowPlaying: Boolean,
    playbackState: WavePlaybackState,
    playbackErrorMessage: String?,
    reduceAnimations: Boolean,
    viewModel: MainViewModel,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onClearStation: () -> Unit,
    onExpandNowPlaying: () -> Unit,
    isBannerVisible: Boolean = true,
    isScrolling: Boolean = false,
    modifier: Modifier = Modifier
) {
    val transitionDuration = if (reduceAnimations) 0 else 400
    val exitDuration = if (reduceAnimations) 0 else 220

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mobile_intelligent_home_banner")
    ) {
        AnimatedContent(
            targetState = currentStation != null,
            transitionSpec = {
                (fadeIn(tween(transitionDuration, easing = FastOutSlowInEasing)) +
                    scaleIn(
                        initialScale = 0.96f,
                        animationSpec = tween(transitionDuration, easing = FastOutSlowInEasing)
                    ))
                    .togetherWith(
                        fadeOut(tween(exitDuration, easing = FastOutSlowInEasing)) +
                            scaleOut(
                                targetScale = 0.97f,
                                animationSpec = tween(exitDuration, easing = FastOutSlowInEasing)
                            )
                    )
                    .using(SizeTransform(clip = false))
            },
            label = "home_banner_state_transform"
        ) { hasActiveStation ->
            if (!hasActiveStation || currentStation == null) {
                DynamicWaveAtmosphereWelcomePanel(
                    userName = userName,
                    isVisible = isBannerVisible,
                    reduceAnimations = reduceAnimations,
                    isScrolling = isScrolling
                )
            } else {
                IntegratedActivePlayerBanner(
                    station = currentStation,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    canExpandNowPlaying = canExpandNowPlaying,
                    playbackState = playbackState,
                    playbackErrorMessage = playbackErrorMessage,
                    reduceAnimations = reduceAnimations,
                    viewModel = viewModel,
                    onPlayPause = onPlayPause,
                    onPrev = onPrev,
                    onNext = onNext,
                    onRetry = onRetry,
                    onToggleFavorite = onToggleFavorite,
                    onClearStation = onClearStation,
                    onExpandNowPlaying = onExpandNowPlaying
                )
            }
        }
    }
}

@Composable
private fun IntegratedActivePlayerBanner(
    station: Station,
    isPlaying: Boolean,
    isLoading: Boolean,
    canExpandNowPlaying: Boolean,
    playbackState: WavePlaybackState,
    playbackErrorMessage: String?,
    reduceAnimations: Boolean,
    viewModel: MainViewModel,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onClearStation: () -> Unit,
    onExpandNowPlaying: () -> Unit
) {
    val palette = LocalMobilePalette.current
    val haptic = LocalHapticFeedback.current

    // Smooth artwork-extracted adaptive background tint
    val rawStationAccent = rememberStationArtworkSeedColor(station, palette.primaryAccent)
    val animatedTint by animateColorAsState(
        targetValue = rawStationAccent,
        animationSpec = tween(if (reduceAnimations) 0 else 320),
        label = "player_station_tint"
    )

    val cardStart = if (palette.isDark) {
        lerp(palette.surface, animatedTint, 0.24f)
    } else {
        lerp(palette.surface, animatedTint, 0.14f)
    }
    val cardEnd = if (palette.isDark) {
        lerp(palette.surfaceSubtle, animatedTint, 0.12f)
    } else {
        lerp(palette.selectedBackground, palette.surface, 0.50f)
    }

    val isFailure = playbackState.isRecoverableFailure
    val isConnecting = isLoading || playbackState.isLoadingOrRecovering

    val favScale by animateFloatAsState(
        targetValue = if (station.isFavorite) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "banner_fav_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(cardStart, cardEnd)))
            .clickable(
                enabled = canExpandNowPlaying,
                role = Role.Button,
                onClickLabel = "Open full-screen Now Playing",
                onClick = onExpandNowPlaying
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("mobile_active_player_banner")
    ) {
        // Top row: Artwork + Station Name & Status + Favorite + Expand + Close (compact height ~15% slimmer)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StationLogoImage(
                station = station,
                thumbnailSizeDp = 46.dp,
                shape = RoundedCornerShape(12.dp),
                viewModel = viewModel,
                modifier = Modifier.size(46.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = station.name,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val statusDotColor = when {
                        isFailure -> palette.errorText
                        isPlaying -> palette.liveGreen
                        isConnecting -> palette.primaryAccent
                        else -> palette.secondaryText
                    }
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Text(
                        text = when {
                            playbackState == WavePlaybackState.NETWORK_UNAVAILABLE -> "Unavailable"
                            playbackState == WavePlaybackState.STATION_UNAVAILABLE ||
                                playbackState == WavePlaybackState.PLAYBACK_FAILED -> "Unavailable"
                            playbackState == WavePlaybackState.RECONNECTING -> "Connecting"
                            isConnecting -> "Connecting"
                            isPlaying -> "LIVE"
                            else -> "Paused"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isFailure) palette.errorText else palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Expand to Full-Screen Now Playing (48dp touch target)
            if (canExpandNowPlaying) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onExpandNowPlaying()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mobile_banner_expand_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInFull,
                        contentDescription = "Expand Now Playing",
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Close / Stop button to restore Welcome Banner (48dp touch target)
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClearStation()
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mobile_banner_close_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Stop radio and return to welcome banner",
                    tint = palette.secondaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Concise error banner with retry button on playback failure
        if (isFailure) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.errorContainer.copy(alpha = if (palette.isDark) 0.72f else 0.90f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = playbackErrorMessage?.takeIf { it.isNotBlank() } ?: "Couldn't reach this stream.",
                    fontSize = 12.sp,
                    color = palette.errorText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp),
                    color = palette.primaryAccent,
                    modifier = Modifier.testTag("mobile_banner_retry_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Retry stream",
                            tint = palette.onAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Retry",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onAccent
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bottom row: Subtle playback-state waveform + Clean rounded playback controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MobilePlaybackWaveform(
                isActive = isPlaying && !isFailure,
                accentColor = palette.primaryAccent.copy(alpha = 0.78f),
                mutedColor = palette.secondaryText.copy(alpha = 0.24f),
                reduceAnimations = reduceAnimations,
                subtle = true,
                modifier = Modifier
                    .weight(1f)
                    .height(16.dp)
                    .padding(end = 12.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Favorite toggle (48dp touch target)
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleFavorite(station.id)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mobile_banner_favorite_button")
                ) {
                    Icon(
                        imageVector = if (station.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (station.isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (station.isFavorite) palette.primaryAccent else palette.secondaryText,
                        modifier = Modifier
                            .size(20.dp)
                            .scale(favScale)
                    )
                }

                // Previous station (48dp touch target)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrev()
                            }
                        )
                        .semantics { contentDescription = "Previous station" }
                        .testTag("mobile_banner_prev_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(palette.surface.copy(alpha = if (palette.isDark) 0.68f else 0.84f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = null,
                            tint = palette.primaryText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Play / Pause / Loading / Retry primary circular button (48dp touch target)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isFailure) onRetry() else onPlayPause()
                            }
                        )
                        .semantics {
                            contentDescription = when {
                                isFailure -> "Retry playback"
                                isPlaying -> "Pause"
                                else -> "Play"
                            }
                        }
                        .testTag("mobile_banner_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(palette.primaryAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isConnecting -> {
                                CircularProgressIndicator(
                                    color = palette.onAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            isFailure -> {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = palette.onAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            isPlaying -> {
                                Icon(
                                    imageVector = Icons.Default.Pause,
                                    contentDescription = null,
                                    tint = palette.onAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = palette.onAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                // Next station (48dp touch target)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            }
                        )
                        .semantics { contentDescription = "Next station" }
                        .testTag("mobile_banner_next_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(palette.surface.copy(alpha = if (palette.isDark) 0.68f else 0.84f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = null,
                            tint = palette.primaryText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Lightweight playback-state waveform indicator.
 * Animates smoothly only while playing (and when reduceAnimations is off),
 * settling cleanly to a flat idle line when paused.
 */
@Composable
fun MobilePlaybackWaveform(
    isActive: Boolean,
    accentColor: Color,
    mutedColor: Color,
    reduceAnimations: Boolean,
    subtle: Boolean = false,
    modifier: Modifier = Modifier
) {
    val activeWeight by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = tween(if (reduceAnimations) 0 else 240),
        label = "waveform_active_weight"
    )

    val phase = if (isActive && !reduceAnimations) {
        val transition = rememberInfiniteTransition(label = "mobile_waveform")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (subtle) 1700 else 1450, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "mobile_waveform_phase"
        ).value
    } else {
        0f
    }

    Canvas(modifier = modifier) {
        val barCount = if (subtle) 18 else 20
        val barWidth = (if (subtle) 2.5.dp else 3.dp).toPx()
        val gap = ((size.width - barCount * barWidth) / (barCount - 1).coerceAtLeast(1))
            .coerceAtLeast(2.dp.toPx())
        val maxH = size.height
        val minH = (if (subtle) 2.5.dp else 3.dp).toPx()

        for (i in 0 until barCount) {
            val left = i * (barWidth + gap)
            if (left + barWidth > size.width + 1f) break
            val wave = if (isActive) {
                val s1 = sin(phase + i * 0.55f)
                val s2 = sin(phase * 1.35f + i * 0.92f) * 0.35f
                val maxAmp = if (subtle) 0.78f else 0.95f
                ((s1 + s2 + 1.35f) / 2.7f).coerceIn(0.16f, maxAmp)
            } else {
                0.18f
            }
            val heightFrac = 0.18f + (wave - 0.18f) * activeWeight
            val barH = (maxH * heightFrac).coerceIn(minH, maxH)
            val top = (maxH - barH) / 2f
            drawRoundRect(
                color = lerp(mutedColor, accentColor, activeWeight * 0.80f + 0.15f),
                topLeft = Offset(left, top),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
