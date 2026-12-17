package com.example.ui.mobile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Station
import com.example.playback.WavePlaybackState
import com.example.ui.MainViewModel
import com.example.ui.StationFallbackStyle
import com.example.ui.StationLogoImage
import kotlinx.coroutines.launch

/**
 * Pure policy helpers for Mobile Full-Screen Now Playing gating and adaptive theme calculation.
 */
object MobileNowPlayingPolicy {
    /**
     * Full-screen Now Playing becomes accessible only after the active station has
     * successfully started playing (and remains accessible if subsequently paused).
     */
    fun canExpandNowPlaying(
        currentStation: Station?,
        hasCurrentStationStartedPlaying: Boolean,
        isPlaying: Boolean
    ): Boolean {
        if (currentStation == null) return false
        return hasCurrentStationStartedPlaying || isPlaying
    }

    /**
     * Resolves soft, accessible adaptive gradient colors derived from the station's color metadata
     * with a clean neutral/lavender fallback when artwork is unavailable.
     */
    fun resolveAdaptiveBackground(
        station: Station?,
        palette: MobileWavePalette
    ): Pair<Color, Color> {
        val seedColor = if (station == null) {
            palette.primaryAccent
        } else {
            val parsed = runCatching {
                val raw = station.color.trim()
                if (raw.startsWith("#") && (raw.length == 7 || raw.length == 9)) {
                    Color(android.graphics.Color.parseColor(raw))
                } else null
            }.getOrNull()
            parsed ?: StationFallbackStyle.gradientFor(station).lastOrNull() ?: palette.primaryAccent
        }
        return ArtworkColorSampler.buildAdaptiveGradient(seedColor, palette)
    }
}

/**
 * Premium, native-Android Full-Screen Now Playing overlay strictly for Mobile devices (<= 767dp).
 *
 * Layout order:
 * 1. Now Playing header (collapse button + title + minimal sleep timer icon & active countdown)
 * 2. Compacted high-res station artwork (16dp radius) with swipe-down to collapse
 * 3. Station name & Favorite button
 * 4. Accurate live playback status (LIVE, Paused, Connecting, Unavailable)
 * 5. Subtle playback-state waveform (animates ONLY while playing)
 * 6. Previous, Play/Pause, Next controls (with haptic feedback)
 * 7. Minimal Android-style volume slider
 * 8. Vertically scrollable "Suggested for you" horizontal carousel
 */
@Composable
fun MobileNowPlayingOverlay(
    visible: Boolean,
    station: Station?,
    isPlaying: Boolean,
    isLoading: Boolean,
    playbackState: WavePlaybackState,
    playbackErrorMessage: String?,
    volume: Float,
    sleepTimerRemainingSeconds: Int,
    suggestedStations: List<Station> = emptyList(),
    reduceAnimations: Boolean,
    viewModel: MainViewModel,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onSelectSuggestedStation: (Station) -> Unit = {}
) {
    val expandMs = if (reduceAnimations) 0 else 290
    val collapseMs = if (reduceAnimations) 0 else 250

    AnimatedVisibility(
        visible = visible && station != null,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(durationMillis = expandMs, easing = FastOutSlowInEasing)
        ) + fadeIn(tween(durationMillis = if (reduceAnimations) 0 else 220)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(durationMillis = collapseMs, easing = FastOutSlowInEasing)
        ) + fadeOut(tween(durationMillis = if (reduceAnimations) 0 else 180))
    ) {
        val activeStation = station ?: return@AnimatedVisibility
        val palette = LocalMobilePalette.current
        val haptic = LocalHapticFeedback.current
        val density = LocalDensity.current
        val scope = rememberCoroutineScope()

        BackHandler(enabled = true) {
            onCollapse()
        }

        // Smooth adaptive background extracted from the actual station artwork bitmap
        val artworkSeedColor = rememberStationArtworkSeedColor(activeStation, palette.primaryAccent)
        val (targetTop, targetBottom) = remember(artworkSeedColor, palette) {
            ArtworkColorSampler.buildAdaptiveGradient(artworkSeedColor, palette)
        }
        val bgAnimMs = if (reduceAnimations) 0 else 320
        val animatedTop by animateColorAsState(
            targetValue = targetTop,
            animationSpec = tween(bgAnimMs, easing = FastOutSlowInEasing),
            label = "now_playing_bg_top"
        )
        val animatedBottom by animateColorAsState(
            targetValue = targetBottom,
            animationSpec = tween(bgAnimMs, easing = FastOutSlowInEasing),
            label = "now_playing_bg_bottom"
        )

        val isFailure = playbackState.isRecoverableFailure
        val isConnecting = isLoading || playbackState.isLoadingOrRecovering
        var showSleepTimerSheet by remember { mutableStateOf(false) }

        val favScale by animateFloatAsState(
            targetValue = if (activeStation.isFavorite) 1.14f else 1.0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
            label = "now_playing_fav_scale"
        )

        // Smooth swipe-down-to-collapse from anywhere on the screen when at top of scroll,
        // without interfering with vertical scrolling down to "Suggested for you".
        val dragOffsetY = remember { Animatable(0f) }
        val collapseThresholdPx = with(density) { 108.dp.toPx() }
        val scrollState = rememberScrollState()

        val collapseNestedScrollConnection = remember(scrollState, collapseThresholdPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source == NestedScrollSource.UserInput && dragOffsetY.value > 0f && available.y < 0f) {
                        val next = (dragOffsetY.value + available.y).coerceAtLeast(0f)
                        val consumedY = next - dragOffsetY.value
                        scope.launch { dragOffsetY.snapTo(next) }
                        return Offset(0f, consumedY)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    if (source == NestedScrollSource.UserInput && scrollState.value == 0 && available.y > 0f) {
                        val next = (dragOffsetY.value + available.y).coerceAtLeast(0f)
                        scope.launch { dragOffsetY.snapTo(next) }
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (dragOffsetY.value > 0f) {
                        if (dragOffsetY.value >= collapseThresholdPx || available.y > 900f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dragOffsetY.snapTo(0f)
                            onCollapse()
                        } else {
                            dragOffsetY.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                        return available
                    }
                    return Velocity.Zero
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = dragOffsetY.value
                }
                .background(Brush.verticalGradient(listOf(animatedTop, animatedBottom)))
                .nestedScroll(collapseNestedScrollConnection)
                .testTag("mobile_now_playing_screen")
        ) {
            // Reduced ~12% from previous (196..272dp -> 172..236dp) for cleaner proportions
            val artworkSize = (maxWidth - 104.dp).coerceIn(172.dp, 236.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(scrollState)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Subtle native swipe-down grab handle
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(palette.secondaryText.copy(alpha = 0.28f))
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            // 1. Header: Collapse button (left) + Centered "Now Playing" + Minimal Sleep Timer (right)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(
                                            role = Role.Button,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onCollapse()
                                            }
                                        )
                                        .semantics { contentDescription = "Collapse Now Playing" }
                                        .testTag("mobile_now_playing_collapse_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(palette.surface.copy(alpha = if (palette.isDark) 0.45f else 0.72f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = palette.primaryText,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Now Playing",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.1.sp,
                                        color = palette.primaryText,
                                        textAlign = TextAlign.Center
                                    )
                                    if (sleepTimerRemainingSeconds > 0) {
                                        Text(
                                            text = "Sleep in ${ArtworkColorSampler.formatSleepCountdown(sleepTimerRemainingSeconds)}",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.primaryAccent,
                                            modifier = Modifier.testTag("mobile_now_playing_sleep_countdown")
                                        )
                                    }
                                }

                                // Minimal Sleep Timer Button (48dp touch target)
                                val isTimerActive = sleepTimerRemainingSeconds > 0
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(
                                            role = Role.Button,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                showSleepTimerSheet = true
                                            }
                                        )
                                        .semantics {
                                            contentDescription = if (isTimerActive) {
                                                "Sleep timer active, ${ArtworkColorSampler.formatSleepCountdown(sleepTimerRemainingSeconds)} remaining"
                                            } else {
                                                "Sleep timer"
                                            }
                                        }
                                        .testTag("mobile_now_playing_sleep_timer_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isTimerActive) palette.selectedBackground
                                                else palette.surface.copy(alpha = if (palette.isDark) 0.45f else 0.72f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isTimerActive) Icons.Filled.Bedtime else Icons.Outlined.Bedtime,
                                            contentDescription = null,
                                            tint = if (isTimerActive) palette.primaryAccent else palette.primaryText,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            // 2. Refined Station Artwork (~12% smaller, clean 16dp corners, smooth crossfade)
                            AnimatedContent(
                                targetState = activeStation,
                                transitionSpec = {
                                    (fadeIn(tween(if (reduceAnimations) 0 else 240)) +
                                        scaleIn(initialScale = 0.96f, animationSpec = tween(if (reduceAnimations) 0 else 240)))
                                        .togetherWith(
                                            fadeOut(tween(if (reduceAnimations) 0 else 160)) +
                                                scaleOut(targetScale = 0.96f, animationSpec = tween(if (reduceAnimations) 0 else 160))
                                        )
                                },
                                label = "now_playing_artwork_transition"
                            ) { current ->
                                StationLogoImage(
                                    station = current,
                                    thumbnailSizeDp = artworkSize,
                                    shape = RoundedCornerShape(16.dp),
                                    viewModel = viewModel,
                                    modifier = Modifier.size(artworkSize)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // 3. Station Name + Accurate Playback Status + Favorite Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            AnimatedContent(
                                targetState = activeStation.name,
                                transitionSpec = {
                                    fadeIn(tween(if (reduceAnimations) 0 else 240))
                                        .togetherWith(fadeOut(tween(if (reduceAnimations) 0 else 160)))
                                },
                                label = "now_playing_station_name_transition"
                            ) { stationTitle ->
                                Text(
                                    text = stationTitle,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.4).sp,
                                    color = palette.primaryText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            // 4. Accurate Live Playback Status: LIVE, Paused, Connecting, Unavailable
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val dotColor = when {
                                    isFailure -> palette.errorText
                                    isPlaying -> palette.liveGreen
                                    isConnecting -> palette.primaryAccent
                                    else -> palette.secondaryText
                                }
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = when {
                                        isFailure -> "Unavailable"
                                        isConnecting -> "Connecting"
                                        isPlaying -> "LIVE"
                                        else -> "Paused"
                                    },
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isFailure) palette.errorText else palette.secondaryText,
                                    modifier = Modifier.testTag("mobile_now_playing_status_label")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleFavorite(activeStation.id)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("mobile_now_playing_favorite_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(palette.surface.copy(alpha = if (palette.isDark) 0.45f else 0.72f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (activeStation.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = if (activeStation.isFavorite) "Remove from favorites" else "Add to favorites",
                                    tint = if (activeStation.isFavorite) palette.primaryAccent else palette.secondaryText,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .scale(favScale)
                                )
                            }
                        }
                    }

                    // Concise inline failure notice + Retry action
                    if (isFailure) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.errorContainer.copy(alpha = if (palette.isDark) 0.72f else 0.90f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = playbackErrorMessage?.takeIf { it.isNotBlank() } ?: "Couldn't reach this radio stream.",
                                fontSize = 12.5.sp,
                                color = palette.errorText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRetry()
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = palette.primaryAccent,
                                modifier = Modifier.testTag("mobile_now_playing_retry_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Retry",
                                        tint = palette.onAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Retry",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.onAccent
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // 5. Subtle Playback-State Waveform (animates ONLY while actively playing; NO fake seek bar)
                    MobilePlaybackWaveform(
                        isActive = isPlaying && !isFailure,
                        accentColor = palette.primaryAccent.copy(alpha = 0.82f),
                        mutedColor = palette.secondaryText.copy(alpha = 0.24f),
                        reduceAnimations = reduceAnimations,
                        subtle = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .height(26.dp)
                            .testTag("mobile_now_playing_waveform")
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    // 6. Primary Playback Controls: Previous, Circular Play/Pause, Next (with haptics)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(palette.surface.copy(alpha = if (palette.isDark) 0.50f else 0.76f))
                                .clickable(
                                    role = Role.Button,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onPrev()
                                    }
                                )
                                .semantics { contentDescription = "Previous station" }
                                .testTag("mobile_now_playing_prev_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipPrevious,
                                contentDescription = null,
                                tint = palette.primaryText,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .background(palette.primaryAccent)
                                .clickable(
                                    role = Role.Button,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (isFailure) onRetry() else onPlayPause()
                                    }
                                )
                                .semantics {
                                    contentDescription = when {
                                        isFailure -> "Retry stream"
                                        isPlaying -> "Pause radio"
                                        else -> "Play radio"
                                    }
                                }
                                .testTag("mobile_now_playing_play_pause_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                isConnecting -> {
                                    CircularProgressIndicator(
                                        color = palette.onAccent,
                                        strokeWidth = 2.6.dp,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                isFailure -> {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = palette.onAccent,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                isPlaying -> {
                                    Icon(
                                        imageVector = Icons.Default.Pause,
                                        contentDescription = null,
                                        tint = palette.onAccent,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = palette.onAccent,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(palette.surface.copy(alpha = if (palette.isDark) 0.50f else 0.76f))
                                .clickable(
                                    role = Role.Button,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onNext()
                                    }
                                )
                                .semantics { contentDescription = "Next station" }
                                .testTag("mobile_now_playing_next_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = null,
                                tint = palette.primaryText,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // 7. Minimal Android-style Volume Slider
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                            contentDescription = "Lower volume",
                            tint = palette.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                        Slider(
                            value = volume,
                            onValueChange = onVolumeChange,
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.primaryAccent,
                                activeTrackColor = palette.primaryAccent,
                                inactiveTrackColor = palette.surfaceSubtle.copy(alpha = 0.85f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mobile_now_playing_volume_slider")
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Higher volume",
                            tint = palette.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // 8. Contextual "Suggested for you" horizontal carousel cleanly spaced below player controls
                if (suggestedStations.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    NowPlayingSuggestedForYouSection(
                        stations = suggestedStations,
                        reduceAnimations = reduceAnimations,
                        viewModel = viewModel,
                        onSelectStation = { selected ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectSuggestedStation(selected)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            if (showSleepTimerSheet) {
                MobileSleepTimerBottomSheet(
                    remainingSeconds = sleepTimerRemainingSeconds,
                    onSelectMinutes = { mins ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetSleepTimer(mins)
                        showSleepTimerSheet = false
                    },
                    onDismiss = { showSleepTimerSheet = false }
                )
            }
        }
    }
}

/**
 * Clean Material 3 Sleep Timer bottom sheet with all requested presets plus custom duration.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobileSleepTimerBottomSheet(
    remainingSeconds: Int,
    onSelectMinutes: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMobilePalette.current
    var showCustomInput by remember { mutableStateOf(false) }
    var customMinutesText by remember { mutableStateOf("") }

    val presets = remember {
        listOf(
            0 to "Off",
            15 to "15 minutes",
            30 to "30 minutes",
            45 to "45 minutes",
            60 to "60 minutes",
            90 to "90 minutes",
            120 to "120 minutes"
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        contentColor = palette.primaryText,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
                .testTag("mobile_sleep_timer_sheet"),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Sleep timer",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryText
                )
                if (remainingSeconds > 0) {
                    Text(
                        text = "${ArtworkColorSampler.formatSleepCountdown(remainingSeconds)} left",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primaryAccent
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surfaceSubtle)
            ) {
                presets.forEachIndexed { idx, (minutes, label) ->
                    val isSelected = if (minutes == 0) {
                        remainingSeconds == 0
                    } else {
                        val remMins = (remainingSeconds + 59) / 60
                        remainingSeconds > 0 && remMins == minutes
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable(
                                role = Role.Button,
                                onClick = { onSelectMinutes(minutes) }
                            )
                            .padding(horizontal = 16.dp)
                            .testTag("sleep_timer_option_$minutes"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = label,
                            fontSize = 14.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) palette.primaryAccent else palette.primaryText
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (idx < presets.lastIndex) {
                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                // Custom duration row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable(
                            role = Role.Button,
                            onClick = { showCustomInput = !showCustomInput }
                        )
                        .padding(horizontal = 16.dp)
                        .testTag("sleep_timer_option_custom"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Custom duration",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.primaryText
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = palette.secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (showCustomInput) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = customMinutesText,
                            onValueChange = { input ->
                                customMinutesText = input.filter { it.isDigit() }.take(3)
                            },
                            placeholder = { Text("Minutes (1–480)", fontSize = 13.sp, color = palette.secondaryText) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    val mins = customMinutesText.toIntOrNull()
                                    if (mins != null && mins in 1..480) {
                                        onSelectMinutes(mins)
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = palette.surface,
                                unfocusedContainerColor = palette.surface,
                                focusedBorderColor = palette.primaryAccent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = palette.primaryText,
                                unfocusedTextColor = palette.primaryText
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sleep_timer_custom_input")
                        )

                        val validCustom = customMinutesText.toIntOrNull()?.let { it in 1..480 } == true
                        Surface(
                            onClick = {
                                val mins = customMinutesText.toIntOrNull()
                                if (mins != null && mins in 1..480) {
                                    onSelectMinutes(mins)
                                }
                            },
                            enabled = validCustom,
                            shape = RoundedCornerShape(12.dp),
                            color = if (validCustom) palette.primaryAccent else palette.surface,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sleep_timer_custom_apply")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Set",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (validCustom) palette.onAccent else palette.secondaryText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact, borderless adaptive "Suggested for you" horizontal carousel displayed below the
 * Audio Output selector inside the mobile Full-Screen Now Playing screen.
 */
@Composable
private fun NowPlayingSuggestedForYouSection(
    stations: List<Station>,
    reduceAnimations: Boolean,
    viewModel: MainViewModel,
    onSelectStation: (Station) -> Unit
) {
    val palette = LocalMobilePalette.current
    val cardSurface = palette.surface.copy(alpha = if (palette.isDark) 0.42f else 0.72f)
    val playBadgeBg = palette.surface.copy(alpha = if (palette.isDark) 0.86f else 0.94f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mobile_now_playing_suggested_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Suggested for you",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            color = palette.primaryText,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .testTag("mobile_now_playing_suggested_title")
        )

        AnimatedContent(
            targetState = stations,
            transitionSpec = {
                fadeIn(tween(if (reduceAnimations) 0 else 240))
                    .togetherWith(fadeOut(tween(if (reduceAnimations) 0 else 160)))
            },
            label = "now_playing_suggested_list_transition"
        ) { currentSuggestions ->
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mobile_now_playing_suggested_row")
            ) {
                items(currentSuggestions, key = { "np_suggested_${it.id}" }) { station ->
                    val metadataSubtitle = remember(station.id, station.category, station.language, station.isDynamicAir) {
                        StationMetadataFormatter.formatCategoryLanguage(station)
                    }
                    Column(
                        modifier = Modifier
                            .width(86.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardSurface)
                            .clickable(
                                role = Role.Button,
                                onClick = { onSelectStation(station) }
                            )
                            .semantics {
                                contentDescription = "Switch to ${station.name}"
                            }
                            .padding(5.dp)
                            .testTag("now_playing_suggested_card_${station.id}"),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            StationLogoImage(
                                station = station,
                                thumbnailSizeDp = 76.dp,
                                shape = RoundedCornerShape(12.dp),
                                viewModel = viewModel,
                                modifier = Modifier.fillMaxSize()
                            )

                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(playBadgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = palette.primaryText,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(5.dp))

                        Text(
                            text = station.name,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp)
                        )

                        if (metadataSubtitle.isNotEmpty()) {
                            Text(
                                text = metadataSubtitle,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Normal,
                                color = palette.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp)
                                    .testTag("now_playing_suggested_meta_${station.id}")
                            )
                        }
                    }
                }
            }
        }
    }
}
