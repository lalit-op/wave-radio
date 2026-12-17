package com.example.ui.mobile

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.Station
import com.example.ui.MainViewModel
import com.example.ui.StationLogoImage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared persistent layout mode for the Mobile Stations and Favorites screens.
 * Rectangular list view is the default; square grid view adapts cleanly to width.
 * Home screen intentionally remains independent of this preference.
 */
enum class MobileStationsLayoutMode(val wireValue: String) {
    LIST("list"),
    GRID("grid");

    fun toggled(): MobileStationsLayoutMode = when (this) {
        LIST -> GRID
        GRID -> LIST
    }

    companion object {
        fun fromWire(value: String?): MobileStationsLayoutMode {
            return entries.firstOrNull {
                it.wireValue.equals(value?.trim(), ignoreCase = true) ||
                    it.name.equals(value?.trim(), ignoreCase = true)
            } ?: LIST
        }
    }
}

/**
 * Pure, JVM-testable policies for the Mobile Stations & Favorites screens:
 * - Adaptive grid column count (3 columns on standard phones, scaling cleanly on wider widths).
 * - Category-free language + multi-field search filtering so Stations stays completely
 *   independent of Home screen category chips.
 */
object MobileStationsLayoutPolicy {

    fun computeGridColumns(availableWidthDp: Int): Int {
        return when {
            availableWidthDp < 300 -> 2
            availableWidthDp < 520 -> 3
            availableWidthDp < 680 -> 4
            else -> 5
        }
    }

    fun filterStationsByLanguageAndQuery(
        allStations: List<Station>,
        selectedLanguage: String,
        query: String
    ): List<Station> {
        return com.example.data.StationSearchIndex
            .getOrBuild(allStations)
            .filterByLanguageAndQuery(selectedLanguage, query)
    }
}

/**
 * Minimalistic square station card shared by Stations and Favorites Grid View:
 * - 1:1 aspect ratio rounded station artwork
 * - Small circular play/pause/loading button in bottom-right corner of artwork
 * - Optional favorite-removal heart badge in top-right corner when shown in Favorites
 * - Station name and Category / Language metadata cleanly below artwork
 * - Subtle accent highlight when currently playing
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MobileStationGridCard(
    station: Station,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    viewModel: MainViewModel,
    onPlayClick: () -> Unit,
    onCardClick: () -> Unit,
    onLongPressDetails: (() -> Unit)? = null,
    showRemoveFavorite: Boolean = false,
    onRemoveFavorite: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalMobilePalette.current
    val haptic = LocalHapticFeedback.current
    val metadataSubtitle = remember(station.id, station.category, station.language, station.isDynamicAir) {
        StationMetadataFormatter.formatCategoryLanguage(station)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isCurrent) palette.selectedBackground else palette.surface)
            .combinedClickable(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCardClick()
                },
                onLongClick = onLongPressDetails
            )
            .padding(6.dp)
            .testTag("mobile_station_grid_card_${station.id}"),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
        ) {
            StationLogoImage(
                station = station,
                thumbnailSizeDp = 120.dp,
                shape = RoundedCornerShape(12.dp),
                viewModel = viewModel,
                modifier = Modifier.fillMaxSize()
            )

            // Optional remove-favorite badge on Favorites Grid View
            if (showRemoveFavorite && onRemoveFavorite != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(palette.surface.copy(alpha = if (palette.isDark) 0.86f else 0.92f))
                        .combinedClickable(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRemoveFavorite()
                            }
                        )
                        .semantics { contentDescription = "Remove ${station.name} from favorites" }
                        .testTag("mobile_station_grid_unfav_${station.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Small circular play/pause button in bottom-right corner of the square artwork
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrent) palette.primaryAccent
                        else palette.surface.copy(alpha = if (palette.isDark) 0.90f else 0.94f)
                    )
                    .combinedClickable(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlayClick()
                        }
                    )
                    .semantics {
                        contentDescription = if (isCurrent && isPlaying) {
                            "Pause ${station.name}"
                        } else {
                            "Play ${station.name}"
                        }
                    }
                    .testTag("mobile_station_grid_play_${station.id}"),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isCurrent && isLoading -> {
                        CircularProgressIndicator(
                            color = palette.onAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    isCurrent && isPlaying -> {
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = null,
                            tint = palette.onAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = if (isCurrent) palette.onAccent else palette.primaryText,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = station.name,
            fontSize = 12.5.sp,
            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isCurrent) palette.primaryAccent else palette.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        )

        if (metadataSubtitle.isNotEmpty()) {
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = metadataSubtitle,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Normal,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
                    .testTag("mobile_station_grid_meta_${station.id}")
            )
        }
    }
}

/**
 * Premium, lightweight native Compose animated empty state for the Favorites screen.
 *
 * - Uses the user's selected accent color and respects Light, Dark & System themes.
 * - Gentle floating & pulsing heart with subtle concentric rings & orbiting particles.
 * - Strictly respects Reduce Motion and pauses all infinite animations when the screen
 *   is covered by an overlay, not active, or when the app is backgrounded.
 */
@Composable
fun AnimatedFavoritesEmptyState(
    isVisible: Boolean,
    reduceAnimations: Boolean,
    onExploreStations: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMobilePalette.current
    val haptic = LocalHapticFeedback.current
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

    val shouldAnimate = isVisible && isLifecycleResumed && !reduceAnimations

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp)
            .testTag("mobile_favorites_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        FavoritesHeartIllustration(
            animate = shouldAnimate,
            modifier = Modifier.size(156.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "No favorites yet",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            color = palette.primaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("mobile_favorites_empty_heading")
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Save your favorite radio stations and find them here.",
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = palette.secondaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onExploreStations()
            },
            shape = RoundedCornerShape(14.dp),
            color = palette.primaryAccent,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("mobile_favorites_explore_button")
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Explore stations",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onAccent
                )
            }
        }
    }
}

@Composable
private fun FavoritesHeartIllustration(
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalMobilePalette.current

    // Only instantiate rememberInfiniteTransition when animation is actively allowed,
    // ensuring zero frame ticks or battery overhead while paused or in Reduce Motion.
    val floatPhase: Float
    val pulseScale: Float
    val ringProgress: Float
    val orbitAngleRad: Float

    if (animate) {
        val infiniteTransition = rememberInfiniteTransition(label = "favorites_empty_heart")
        val f by infiniteTransition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "heart_float"
        )
        val s by infiniteTransition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "heart_pulse"
        )
        val r by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "heart_rings"
        )
        val o by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 11000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "heart_particles"
        )
        floatPhase = f
        pulseScale = s
        ringProgress = r
        orbitAngleRad = o
    } else {
        floatPhase = 0f
        pulseScale = 1f
        ringProgress = 0.35f
        orbitAngleRad = 0.4f
    }

    val accent = palette.primaryAccent
    val softAccentBg = palette.selectedBackground

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension * 0.47f
            val baseRadius = size.minDimension * 0.24f

            // Soft radial ambient halo behind the heart
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (palette.isDark) 0.22f else 0.14f),
                        accent.copy(alpha = 0f)
                    ),
                    center = center,
                    radius = maxRadius
                ),
                center = center,
                radius = maxRadius
            )

            // Two staggered subtle pulsing circular rings
            for (ringIdx in 0..1) {
                val p = (ringProgress + ringIdx * 0.5f) % 1f
                val radius = baseRadius + (maxRadius - baseRadius) * p
                val alpha = ((1f - p) * (if (palette.isDark) 0.34f else 0.26f)).coerceIn(0f, 1f)
                drawCircle(
                    color = accent.copy(alpha = alpha),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // 6 delicate surrounding particles with gentle radial breathing
            val particleSpecs = listOf(
                Triple(0.0f, 0.38f, 3.0f),
                Triple(1.05f, 0.43f, 2.2f),
                Triple(2.15f, 0.36f, 2.6f),
                Triple(3.25f, 0.44f, 2.0f),
                Triple(4.30f, 0.39f, 2.8f),
                Triple(5.35f, 0.42f, 2.1f)
            )
            particleSpecs.forEachIndexed { idx, (angleOffset, distFrac, radiusDp) ->
                val angle = orbitAngleRad + angleOffset
                val radialWobble = sin(orbitAngleRad * 2f + idx * 1.1f) * 3.dp.toPx()
                val dist = size.minDimension * distFrac + radialWobble
                val px = center.x + cos(angle) * dist
                val py = center.y + sin(angle) * dist
                val dotAlpha = (0.32f + 0.38f * (0.5f + 0.5f * sin(orbitAngleRad * 2f + idx)))
                    .coerceIn(0.18f, 0.72f)
                drawCircle(
                    color = accent.copy(alpha = dotAlpha),
                    radius = radiusDp.dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }

        // Centered floating & pulsing heart medallion
        Box(
            modifier = Modifier
                .offset(y = (floatPhase * 5f).dp)
                .scale(pulseScale)
                .size(72.dp)
                .clip(CircleShape)
                .background(softAccentBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}
