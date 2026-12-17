package com.example.ui.mobile

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Pure math helpers for the Wave Motion Bottom Navigation bar (JVM-testable).
 */
object WaveNavMotionMath {
    const val SELECTED_ICON_SCALE = 1.20f
    const val COMPASS_ROTATION_DURATION_MS = 3000
    const val TAB_TRANSITION_DURATION_MS = 340
    const val WAVE_CYCLE_DURATION_MS = 5600

    /**
     * Strictly integer harmonic speed multipliers so every layered waveform completes an exact
     * integer number of 2π cycles per loop — mathematically eliminating any wrap-around seam.
     */
    val WAVE_HARMONIC_SPEEDS = intArrayOf(2, 3, 1, 4)

    /**
     * Normalized horizontal anchor (0..1) of each of the 3 fixed navigation tabs.
     */
    fun normalizedOriginForTab(tab: MobileNavTab): Float = when (tab) {
        MobileNavTab.HOME -> 1f / 6f
        MobileNavTab.EXPLORE -> 0.5f
        MobileNavTab.FAVORITES -> 5f / 6f
    }

    /**
     * Pure animation-activation policy: runs only when the navigation bar is visible,
     * the app lifecycle is resumed, and Reduce Motion is disabled.
     */
    fun shouldAnimateMotion(
        isBarVisible: Boolean,
        isLifecycleResumed: Boolean,
        reduceAnimations: Boolean
    ): Boolean = isBarVisible && isLifecycleResumed && !reduceAnimations

    fun transitionDurationMs(reduceAnimations: Boolean): Int =
        if (reduceAnimations) 0 else TAB_TRANSITION_DURATION_MS

    /**
     * Computes wave envelope that peaks near the selected tab origin and gently tapers toward
     * the edges of the bar so waves flow smoothly behind all tabs without visual harshness.
     */
    fun waveEnvelope(normalizedX: Float, originNormalizedX: Float): Float {
        val edgeTaper = sin(normalizedX.coerceIn(0f, 1f) * PI).toFloat().coerceIn(0f, 1f)
        val distance = abs(normalizedX - originNormalizedX)
        val radialFalloff = exp(-distance * 1.45f)
        return (edgeTaper * (0.28f + 0.72f * radialFalloff)).coerceIn(0f, 1f)
    }
}

// Pre-allocated wave layer parameters (frequencyScale, phaseOffsetRad, amplitudeScale, alphaDark, alphaLight, strokeDp)
private val NAV_WAVE_LAYER_CONFIGS: Array<FloatArray> = arrayOf(
    floatArrayOf(0.032f, 0.00f, 1.00f, 0.38f, 0.30f, 1.8f),
    floatArrayOf(0.046f, 1.15f, 0.72f, 0.25f, 0.20f, 1.35f),
    floatArrayOf(0.024f, 2.30f, 0.54f, 0.19f, 0.15f, 1.1f),
    floatArrayOf(0.058f, 3.60f, 0.40f, 0.14f, 0.11f, 0.9f)
)

/**
 * Premium Wave Motion Bottom Navigation Bar for Wave Radio (strictly 3 fixed tabs):
 * - Home (Breathing House animation)
 * - Stations (Stationary frame + continuous 360°/3s rotating compass needle)
 * - Favorites (Rhythmic double-pulse Heartbeat animation)
 *
 * Features continuous layered sinusoidal musical waves radiating outward from the selected
 * tab's position behind all tabs, spring-based ~20% icon expansion, full accent/theme adaptation,
 * lifecycle & visibility pause, battery-saver awareness, and Reduce Motion fallback.
 */
@Composable
fun MobileWaveMotionBottomNavBar(
    activeTab: MobileNavTab,
    showLabels: Boolean = false,
    isBarVisible: Boolean = true,
    reduceAnimations: Boolean = false,
    onSelectTab: (MobileNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMobilePalette.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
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

    val qualityTier = com.example.ui.rememberAnimationQualityTier(
        userReduceMotion = reduceAnimations,
        refreshKey = isLifecycleResumed
    )

    val effectiveReduce = !qualityTier.allowsContinuousMotion
    val animateMotion = WaveNavMotionMath.shouldAnimateMotion(
        isBarVisible = isBarVisible,
        isLifecycleResumed = isLifecycleResumed,
        reduceAnimations = effectiveReduce
    )
    val animMs = WaveNavMotionMath.transitionDurationMs(effectiveReduce)

    // Smoothly transition the musical waveform origin toward the newly selected tab (~340ms)
    val animatedOriginFrac by animateFloatAsState(
        targetValue = WaveNavMotionMath.normalizedOriginForTab(activeTab),
        animationSpec = tween(durationMillis = animMs, easing = FastOutSlowInEasing),
        label = "wave_nav_origin"
    )

    // Continuous traveling wave phase — instantiated ONLY when animation is actively allowed
    val wavePhase = if (animateMotion) {
        val waveTransition = rememberInfiniteTransition(label = "wave_nav_continuous_waves")
        waveTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = WaveNavMotionMath.WAVE_CYCLE_DURATION_MS,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_nav_phase"
        ).value
    } else {
        0f
    }

    // Pre-allocated Path objects reused every frame (zero GC pressure at 60 FPS)
    val waveLayerCount = qualityTier.navWaveLayerCount.coerceIn(0, 4)
    val wavePaths = remember { List(4) { Path() } }
    val rowHorizontalPaddingDp = 8.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.navBarSurface)
            .testTag("mobile_bottom_nav_bar")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.divider)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(if (showLabels) 68.dp else 62.dp)
        ) {
            // Non-intercepting background Canvas rendering flowing musical waves & subtle glow
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(if (animateMotion) "mobile_nav_wave_active" else "mobile_nav_wave_static")
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                // Align wave origin precisely with the center of the selected tab icon
                val padPx = rowHorizontalPaddingDp.toPx()
                val innerW = (w - 2f * padPx).coerceAtLeast(1f)
                val originX = padPx + innerW * animatedOriginFrac
                val originNormInBar = (originX / w).coerceIn(0f, 1f)
                val centerY = if (showLabels) h * 0.42f else h * 0.50f
                val accent = palette.primaryAccent

                // Soft accent glow anchored behind the selected tab
                val glowRadius = (w * 0.24f).coerceAtMost(h * 1.45f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (palette.isDark) 0.20f else 0.14f),
                            accent.copy(alpha = if (palette.isDark) 0.06f else 0.04f),
                            Color.Transparent
                        ),
                        center = Offset(originX, centerY),
                        radius = glowRadius
                    ),
                    center = Offset(originX, centerY),
                    radius = glowRadius
                )

                // Layered sinusoidal musical waves radiating outward from originX toward both ends
                if (animateMotion && waveLayerCount > 0) {
                    val stepPx = qualityTier.waveStepPx.coerceAtLeast(6f)
                    val maxAmp = h * 0.20f

                    for (layerIdx in 0 until waveLayerCount) {
                        val cfg = NAV_WAVE_LAYER_CONFIGS[layerIdx]
                        val freq = cfg[0]
                        val phaseOffset = cfg[1]
                        val speed = WaveNavMotionMath.WAVE_HARMONIC_SPEEDS[layerIdx].toFloat()
                        val ampScale = cfg[2]
                        val alpha = if (palette.isDark) cfg[3] else cfg[4]
                        val strokeWidthPx = cfg[5].dp.toPx()

                        val path = wavePaths[layerIdx]
                        path.reset()

                        var x = 0f
                        var first = true
                        while (x <= w + stepPx) {
                            val clampedX = x.coerceAtMost(w)
                            val normX = clampedX / w
                            val env = WaveNavMotionMath.waveEnvelope(normX, originNormInBar)
                            val distFromOrigin = abs(clampedX - originX)
                            // Subtracting wavePhase * integerSpeed from k * |x - originX| causes wave
                            // crests to travel smoothly outward from the selected icon toward both edges
                            // with zero wrap-around discontinuity.
                            val y = centerY + sin(distFromOrigin * freq - wavePhase * speed + phaseOffset) * maxAmp * ampScale * env
                            if (first) {
                                path.moveTo(clampedX, y)
                                first = false
                            } else {
                                path.lineTo(clampedX, y)
                            }
                            x += stepPx
                        }

                        val edgeFadedBrush = Brush.horizontalGradient(
                            0.00f to accent.copy(alpha = 0f),
                            0.14f to accent.copy(alpha = alpha * 0.52f),
                            originNormInBar.coerceIn(0.16f, 0.84f) to accent.copy(alpha = alpha),
                            0.86f to accent.copy(alpha = alpha * 0.52f),
                            1.00f to accent.copy(alpha = 0f),
                            startX = 0f,
                            endX = w
                        )

                        // Soft luminous outer halo on primary musical wave
                        if (layerIdx == 0) {
                            val haloBrush = Brush.horizontalGradient(
                                0.00f to accent.copy(alpha = 0f),
                                originNormInBar.coerceIn(0.15f, 0.85f) to accent.copy(alpha = alpha * 0.34f),
                                1.00f to accent.copy(alpha = 0f),
                                startX = 0f,
                                endX = w
                            )
                            drawPath(
                                path = path,
                                brush = haloBrush,
                                style = Stroke(width = strokeWidthPx * 3.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        drawPath(
                            path = path,
                            brush = edgeFadedBrush,
                            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }

            // Fixed 3-Tab Foreground Row (icons stay cleanly visible above animated waves)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = rowHorizontalPaddingDp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MobileNavTab.entries.forEach { tab ->
                    val isSelected = activeTab == tab
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) WaveNavMotionMath.SELECTED_ICON_SCALE else 1.0f,
                        animationSpec = if (reduceAnimations) {
                            tween(0)
                        } else {
                            spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        },
                        label = "nav_icon_scale_${tab.name}"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) palette.primaryAccent else palette.secondaryText,
                        animationSpec = tween(animMs),
                        label = "nav_icon_tint_${tab.name}"
                    )
                    val staticPillColor by animateColorAsState(
                        targetValue = if (isSelected && reduceAnimations) {
                            palette.selectedBackground
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(animMs),
                        label = "nav_static_pill_${tab.name}"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSelectTab(tab)
                                }
                            )
                            .semantics {
                                contentDescription = tab.accessibilityLabel
                                selected = isSelected
                            }
                            .padding(vertical = 4.dp)
                            .testTag("mobile_nav_tab_${tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(
                                    width = if (showLabels) 52.dp else 56.dp,
                                    height = if (showLabels) 34.dp else 44.dp
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .background(staticPillColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                when (tab) {
                                    MobileNavTab.HOME -> BreathingHouseNavIcon(
                                        isSelected = isSelected,
                                        animate = isSelected && animateMotion,
                                        tint = iconTint,
                                        accentGlow = palette.primaryAccent
                                    )

                                    MobileNavTab.EXPLORE -> RotatingCompassNavIcon(
                                        isSelected = isSelected,
                                        animate = isSelected && animateMotion,
                                        tint = iconTint,
                                        accentGlow = palette.primaryAccent
                                    )

                                    MobileNavTab.FAVORITES -> HeartbeatNavIcon(
                                        isSelected = isSelected,
                                        animate = isSelected && animateMotion,
                                        tint = iconTint,
                                        accentGlow = palette.primaryAccent
                                    )
                                }
                            }
                        }

                        if (showLabels) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = iconTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("mobile_nav_label_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Home Tab — Breathing House Animation:
 * Stable, crisp house outline with gentle continuous breathing scale and soft animated interior glow.
 */
@Composable
private fun BreathingHouseNavIcon(
    isSelected: Boolean,
    animate: Boolean,
    tint: Color,
    accentGlow: Color
) {
    val breathScale: Float
    val glowAlpha: Float

    if (animate) {
        val transition = rememberInfiniteTransition(label = "home_breathing_house")
        val b by transition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "house_breath_scale"
        )
        val g by transition.animateFloat(
            initialValue = 0.14f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "house_inner_glow"
        )
        breathScale = b
        glowAlpha = g
    } else {
        breathScale = 1f
        glowAlpha = if (isSelected) 0.24f else 0f
    }

    val housePath = remember { Path() }
    val roofPath = remember { Path() }
    val fillPath = remember { Path() }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = breathScale
                scaleY = breathScale
            }
    ) {
        val w = size.width
        val h = size.height
        val strokePx = (if (isSelected) 2.1.dp else 1.8.dp).toPx()

        // Interior warm breathing glow inside the house silhouette
        if (glowAlpha > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentGlow.copy(alpha = glowAlpha), Color.Transparent),
                    center = Offset(w * 0.50f, h * 0.62f),
                    radius = w * 0.42f
                ),
                center = Offset(w * 0.50f, h * 0.62f),
                radius = w * 0.42f
            )
        }

        // House body (stable recognizable walls + subtle inner door arch)
        housePath.reset()
        housePath.moveTo(w * 0.20f, h * 0.46f)
        housePath.lineTo(w * 0.20f, h * 0.84f)
        housePath.lineTo(w * 0.41f, h * 0.84f)
        housePath.lineTo(w * 0.41f, h * 0.64f)
        housePath.lineTo(w * 0.59f, h * 0.64f)
        housePath.lineTo(w * 0.59f, h * 0.84f)
        housePath.lineTo(w * 0.80f, h * 0.84f)
        housePath.lineTo(w * 0.80f, h * 0.46f)

        if (isSelected) {
            // Soft translucent interior fill when active (reuses pre-allocated Path)
            fillPath.reset()
            fillPath.moveTo(w * 0.50f, h * 0.16f)
            fillPath.lineTo(w * 0.82f, h * 0.46f)
            fillPath.lineTo(w * 0.80f, h * 0.84f)
            fillPath.lineTo(w * 0.20f, h * 0.84f)
            fillPath.lineTo(w * 0.18f, h * 0.46f)
            fillPath.close()
            drawPath(path = fillPath, color = accentGlow.copy(alpha = glowAlpha * 0.55f))
        }

        drawPath(
            path = housePath,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Stable pitched roof line
        roofPath.reset()
        roofPath.moveTo(w * 0.12f, h * 0.50f)
        roofPath.lineTo(w * 0.50f, h * 0.16f)
        roofPath.lineTo(w * 0.88f, h * 0.50f)

        drawPath(
            path = roofPath,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Stations Tab — Rotating Compass Animation:
 * Outer circular compass frame stays 100% stationary while the inner compass needle
 * rotates smoothly 360 degrees every 3 seconds with linear motion while selected.
 */
@Composable
private fun RotatingCompassNavIcon(
    isSelected: Boolean,
    animate: Boolean,
    tint: Color,
    accentGlow: Color
) {
    val needleAngle = if (animate) {
        val transition = rememberInfiniteTransition(label = "stations_compass_needle")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = WaveNavMotionMath.COMPASS_ROTATION_DURATION_MS,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "compass_needle_degrees"
        ).value
    } else {
        42f
    }

    val northNeedle = remember { Path() }
    val southNeedle = remember { Path() }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val center = Offset(w / 2f, h / 2f)
        val outerRadius = size.minDimension * 0.42f
        val strokePx = (if (isSelected) 2.0.dp else 1.8.dp).toPx()

        if (isSelected) {
            drawCircle(
                color = accentGlow.copy(alpha = 0.12f),
                radius = outerRadius,
                center = center
            )
        }

        // Stationary outer compass ring
        drawCircle(
            color = tint,
            radius = outerRadius,
            center = center,
            style = Stroke(width = strokePx)
        )

        // Subtle stationary cardinal ticks (N, E, S, W)
        val tickLen = 1.6.dp.toPx()
        val tickInner = outerRadius - tickLen
        drawLine(tint.copy(alpha = 0.55f), Offset(center.x, center.y - outerRadius), Offset(center.x, center.y - tickInner), strokeWidth = 1.1.dp.toPx(), cap = StrokeCap.Round)
        drawLine(tint.copy(alpha = 0.55f), Offset(center.x, center.y + outerRadius), Offset(center.x, center.y + tickInner), strokeWidth = 1.1.dp.toPx(), cap = StrokeCap.Round)
        drawLine(tint.copy(alpha = 0.55f), Offset(center.x - outerRadius, center.y), Offset(center.x - tickInner, center.y), strokeWidth = 1.1.dp.toPx(), cap = StrokeCap.Round)
        drawLine(tint.copy(alpha = 0.55f), Offset(center.x + outerRadius, center.y), Offset(center.x + tickInner, center.y), strokeWidth = 1.1.dp.toPx(), cap = StrokeCap.Round)

        // Continuously rotating inner compass needle ONLY
        val needleLen = outerRadius * 0.68f
        val needleHalfW = outerRadius * 0.24f

        rotate(degrees = needleAngle, pivot = center) {
            northNeedle.reset()
            northNeedle.moveTo(center.x, center.y - needleLen)
            northNeedle.lineTo(center.x + needleHalfW, center.y)
            northNeedle.lineTo(center.x - needleHalfW, center.y)
            northNeedle.close()
            drawPath(path = northNeedle, color = tint)

            southNeedle.reset()
            southNeedle.moveTo(center.x, center.y + needleLen)
            southNeedle.lineTo(center.x + needleHalfW, center.y)
            southNeedle.lineTo(center.x - needleHalfW, center.y)
            southNeedle.close()
            drawPath(
                path = southNeedle,
                color = tint.copy(alpha = if (isSelected) 0.40f else 0.30f)
            )
        }

        // Crisp pivot dot
        drawCircle(
            color = if (isSelected) accentGlow else tint,
            radius = 1.4.dp.toPx(),
            center = center
        )
    }
}

/**
 * Favorites Tab — Heartbeat Animation:
 * Smooth rhythmic double-pulse ("lub-dub") followed by a brief resting phase,
 * with a subtle radial glow synchronized with the heartbeat.
 */
@Composable
private fun HeartbeatNavIcon(
    isSelected: Boolean,
    animate: Boolean,
    tint: Color,
    accentGlow: Color
) {
    val beatScale: Float
    val beatGlow: Float

    if (animate) {
        val transition = rememberInfiniteTransition(label = "favorites_heartbeat")
        val s by transition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 1550
                    1.00f at 0 using FastOutSlowInEasing
                    1.16f at 160 using FastOutSlowInEasing   // First beat peak (lub)
                    0.99f at 320 using FastOutSlowInEasing   // Dip
                    1.11f at 480 using FastOutSlowInEasing   // Second beat peak (dub)
                    1.00f at 680 using FastOutSlowInEasing   // Settle into resting phase
                    1.00f at 1550
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "heart_beat_scale"
        )
        beatScale = s
        beatGlow = ((s - 0.99f) / 0.17f).coerceIn(0f, 1f)
    } else {
        beatScale = 1.0f
        beatGlow = if (isSelected) 0.25f else 0f
    }

    val heartPath = remember { Path() }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = beatScale
                scaleY = beatScale
            }
    ) {
        val w = size.width
        val h = size.height
        val strokePx = (if (isSelected) 2.0.dp else 1.8.dp).toPx()

        if (isSelected && beatGlow > 0f) {
            val glowRadius = size.minDimension * (0.48f + 0.18f * beatGlow)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentGlow.copy(alpha = 0.16f + 0.24f * beatGlow),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.52f),
                    radius = glowRadius
                ),
                center = Offset(w * 0.5f, h * 0.52f),
                radius = glowRadius
            )
        }

        heartPath.reset()
        heartPath.moveTo(w * 0.50f, h * 0.84f)
        heartPath.cubicTo(
            w * 0.14f, h * 0.62f,
            w * 0.10f, h * 0.28f,
            w * 0.31f, h * 0.20f
        )
        heartPath.cubicTo(
            w * 0.42f, h * 0.16f,
            w * 0.48f, h * 0.24f,
            w * 0.50f, h * 0.31f
        )
        heartPath.cubicTo(
            w * 0.52f, h * 0.24f,
            w * 0.58f, h * 0.16f,
            w * 0.69f, h * 0.20f
        )
        heartPath.cubicTo(
            w * 0.90f, h * 0.28f,
            w * 0.86f, h * 0.62f,
            w * 0.50f, h * 0.84f
        )
        heartPath.close()

        if (isSelected) {
            drawPath(path = heartPath, color = tint)
        } else {
            drawPath(
                path = heartPath,
                color = tint,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}
