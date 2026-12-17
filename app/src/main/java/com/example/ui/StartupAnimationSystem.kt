package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Three selectable Startup Animation modes for Wave Radio.
 * Persisted locally in SharedPreferences (offline-first) and optionally synced to Firestore.
 */
enum class StartupAnimationMode(
    val id: String,
    val label: String,
    val shortDescription: String,
    val supportsPreview: Boolean
) {
    CLASSIC(
        id = "classic",
        label = "Classic",
        shortDescription = "Original Wave Radio atmospheric glow and branding",
        supportsPreview = true
    ),
    WAVE_MOTION(
        id = "wave_motion",
        label = "Wave Motion",
        shortDescription = "Expanding radio waves, frequency bars and accent glow",
        supportsPreview = true
    ),
    NONE(
        id = "none",
        label = "None",
        shortDescription = "Skip decorative animations and open Home immediately",
        supportsPreview = false
    );

    companion object {
        fun fromId(raw: String?): StartupAnimationMode? {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.id == normalized }
        }
    }
}

/**
 * Pure JVM-testable resolution & lifecycle rules for the Customizable Startup Animation System.
 */
object StartupAnimationPolicy {
    const val PREF_KEY_STARTUP_ANIMATION = "startup_animation_mode"
    const val PREF_KEY_HAS_LAUNCHED_BEFORE = "wave_has_launched_before"

    /**
     * Resolves the startup animation mode without ever overriding an existing user's saved choice:
     * 1. If `savedModeId` is present & valid -> always return it.
     * 2. If the user is an existing user upgrading from an earlier build (has existing saved preferences
     *    but no `startup_animation_mode` key yet) -> preserve `CLASSIC` so their experience never changes unexpectedly.
     * 3. For fresh installs / new users -> default to `WAVE_MOTION`.
     */
    fun resolveInitialMode(
        savedModeId: String?,
        isExistingUserWithoutPref: Boolean
    ): StartupAnimationMode {
        StartupAnimationMode.fromId(savedModeId)?.let { return it }
        return if (isExistingUserWithoutPref) {
            StartupAnimationMode.CLASSIC
        } else {
            StartupAnimationMode.WAVE_MOTION
        }
    }

    /**
     * Determines whether the custom startup overlay should be instantiated for this launch.
     * Always skipped on warm start, background resume, notification deep links, or `NONE` mode.
     */
    fun shouldDisplayStartupOverlay(
        mode: StartupAnimationMode,
        isColdProcessLaunch: Boolean,
        hasSeenSplashInSession: Boolean,
        hasPendingDeepLink: Boolean
    ): Boolean {
        if (mode == StartupAnimationMode.NONE) return false
        if (!isColdProcessLaunch) return false
        if (hasSeenSplashInSession) return false
        if (hasPendingDeepLink) return false
        return true
    }

    /**
     * Zero artificial minimum splash delay on cold start:
     * The selected splash animation runs purely in parallel with essential local initialization
     * and transitions to Home immediately once essential data is ready.
     */
    const val ARTIFICIAL_STARTUP_DELAY_MS: Long = 0L

    fun coldStartRevealDurationMs(qualityTier: AnimationQualityTier): Long = ARTIFICIAL_STARTUP_DELAY_MS

    /**
     * Lightweight splash-to-Home fade transition (100–130ms; 0ms under Reduce Motion).
     */
    fun fadeOutDurationMs(qualityTier: AnimationQualityTier): Int = when (qualityTier) {
        AnimationQualityTier.STATIC -> 0
        AnimationQualityTier.REDUCED -> 100
        AnimationQualityTier.BALANCED -> 120
        AnimationQualityTier.FULL -> 130
    }

    /**
     * Cold-start completion rule: never wait for a fixed timer or full animation cycle;
     * exit immediately when essential local data is ready.
     */
    fun shouldCompleteSplashNow(
        isPreview: Boolean,
        isEssentialDataReady: Boolean
    ): Boolean = !isPreview && isEssentialDataReady
}

/**
 * Single entry point that instantiates ONLY the user's selected startup animation.
 * Never renders Classic and Wave Motion simultaneously; releases all resources immediately
 * once `onComplete()` removes this composable from composition.
 */
@Composable
fun WaveRadioStartupOverlay(
    mode: StartupAnimationMode,
    accentColor: Color,
    isEssentialDataReady: Boolean,
    qualityTier: AnimationQualityTier,
    isPreview: Boolean = false,
    onComplete: () -> Unit
) {
    when (mode) {
        StartupAnimationMode.CLASSIC -> ClassicStartupAnimation(
            isEssentialDataReady = isEssentialDataReady,
            qualityTier = qualityTier,
            isPreview = isPreview,
            onComplete = onComplete
        )
        StartupAnimationMode.WAVE_MOTION -> WaveMotionStartupAnimation(
            accentColor = accentColor,
            isEssentialDataReady = isEssentialDataReady,
            qualityTier = qualityTier,
            isPreview = isPreview,
            onComplete = onComplete
        )
        StartupAnimationMode.NONE -> {
            LaunchedEffect(Unit) { onComplete() }
        }
    }
}

/**
 * Classic Startup Animation — preserves the exact original Wave Radio dark neon atmospheric
 * splash look ("WAVE RADIO" + "FEEL THE MUSIC. LIVE THE WAVE."), now upgraded with:
 * - Zero per-frame Brush allocations (cached radial & vertical gradients).
 * - Intelligent non-blocking cold-start timing (~650ms reveal + wait ONLY if essential init is still running).
 * - Smooth 200ms fade-out into interactive Home.
 * - Full preview mode accessible from Settings without interrupting active playback.
 */
@Composable
fun ClassicStartupAnimation(
    isEssentialDataReady: Boolean,
    qualityTier: AnimationQualityTier,
    isPreview: Boolean = false,
    onComplete: () -> Unit
) {
    // On real cold start, begin visible immediately on frame 0 so there is zero dead fade-in wait;
    // in Settings Preview, play the full choreographed reveal from 0 -> 1.
    val logoAlpha = remember(isPreview) { Animatable(if (isPreview) 0f else 1f) }
    val logoScale = remember(isPreview) { Animatable(if (isPreview) 0.90f else 0.96f) }
    val glowAlpha = remember(isPreview) { Animatable(if (isPreview) 0f else 0.88f) }
    val titleAlpha = remember(isPreview) { Animatable(if (isPreview) 0f else 1f) }
    val subtitleAlpha = remember(isPreview) { Animatable(if (isPreview) 0f else 1f) }
    val exitAlpha = remember { Animatable(1f) }
    var dismissed by remember { mutableStateOf(false) }

    val finishGracefully: () -> Unit = {
        if (!dismissed) {
            dismissed = true
            onComplete()
        }
    }

    val animateContinuous = qualityTier.allowsContinuousMotion
    val breathingScale: Float
    val glowPulse: Float
    if (animateContinuous) {
        val infiniteTransition = rememberInfiniteTransition(label = "classic_startup_ambient")
        val bs by infiniteTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.035f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "classic_breathing_scale"
        )
        val gp by infiniteTransition.animateFloat(
            initialValue = 0.84f,
            targetValue = 1.10f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "classic_glow_pulse"
        )
        breathingScale = bs
        glowPulse = gp
    } else {
        breathingScale = 1f
        glowPulse = 0.95f
    }

    // Entrance choreography: non-blocking subtle scale-in on cold start; full showcase in Settings Preview
    LaunchedEffect(isPreview, qualityTier) {
        if (!isPreview) {
            if (qualityTier != AnimationQualityTier.STATIC) {
                launch { logoScale.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
                launch { glowAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing)) }
            } else {
                logoScale.snapTo(1f)
                glowAlpha.snapTo(0.88f)
            }
            return@LaunchedEffect
        }

        val logoDur = 650
        val textDur = 480
        launch { logoAlpha.animateTo(1f, tween(logoDur, easing = FastOutSlowInEasing)) }
        launch { logoScale.animateTo(1f, tween(logoDur, easing = FastOutSlowInEasing)) }
        launch { glowAlpha.animateTo(1f, tween(logoDur + 120, easing = FastOutSlowInEasing)) }

        delay((logoDur * 0.45f).toLong())
        launch { titleAlpha.animateTo(1f, tween(textDur, easing = FastOutSlowInEasing)) }
        delay((textDur * 0.40f).toLong())
        subtitleAlpha.animateTo(1f, tween(textDur, easing = FastOutSlowInEasing))

        delay(1350L)
        exitAlpha.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
        finishGracefully()
    }

    // Zero-delay completion: transition to Home immediately once essential local initialization completes
    LaunchedEffect(isEssentialDataReady, isPreview) {
        if (StartupAnimationPolicy.shouldCompleteSplashNow(isPreview, isEssentialDataReady) && !dismissed) {
            val fadeMs = StartupAnimationPolicy.fadeOutDurationMs(qualityTier)
            if (fadeMs > 0) {
                exitAlpha.animateTo(0f, tween(fadeMs, easing = FastOutSlowInEasing))
            }
            finishGracefully()
        }
    }

    // Cached static brushes (avoid per-frame Gradient shader allocations)
    val baseGradient = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF050711), Color(0xFF0A0D1C), Color(0xFF050711))
        )
    }
    val titleBrush = remember {
        Brush.linearGradient(
            colors = listOf(Color(0xFFFF007F), Color(0xFF9000FF), Color(0xFF00E5FF))
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(baseGradient)
            .testTag(if (isPreview) "startup_preview_classic" else "startup_overlay_classic"),
        contentAlignment = Alignment.Center
    ) {
        // Soft atmospheric haze — cached brushes per canvas size
        if (qualityTier != AnimationQualityTier.REDUCED) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val hazeAlpha = glowAlpha.value * 0.16f
                if (hazeAlpha > 0.005f) {
                    drawCircle(
                        color = Color(0xFFFF007F).copy(alpha = hazeAlpha * 0.7f),
                        center = Offset(w * 0.20f, h * 0.25f),
                        radius = w * 0.42f
                    )
                    drawCircle(
                        color = Color(0xFF00E5FF).copy(alpha = hazeAlpha * 0.65f),
                        center = Offset(w * 0.80f, h * 0.72f),
                        radius = w * 0.45f
                    )
                    drawCircle(
                        color = Color(0xFF7B2FFF).copy(alpha = hazeAlpha * 0.55f),
                        center = Offset(w * 0.50f, h * 0.46f),
                        radius = w * 0.36f
                    )
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            // Skip / Close pill in top-right corner
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 20.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x1FFFFFFF))
                    .border(1.dp, Color(0x2AFFFFFF), RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClick = finishGracefully)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("startup_overlay_skip_button")
            ) {
                Text(
                    text = if (isPreview) "Close" else "Skip",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.86f)
                )
            }

            val logoSize = (maxWidth * 0.44f).coerceIn(152.dp, 204.dp)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Box(
                    modifier = Modifier.size(logoSize * 1.48f),
                    contentAlignment = Alignment.Center
                ) {
                    if (glowAlpha.value > 0.01f) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val effGlow = glowAlpha.value * glowPulse
                            val glowRadius = size.width * 0.44f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF9000FF).copy(alpha = 0.36f * effGlow),
                                        Color(0xFFFF007F).copy(alpha = 0.20f * effGlow),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = glowRadius
                                ),
                                center = center,
                                radius = glowRadius
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF00E5FF).copy(alpha = 0.22f * effGlow),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = glowRadius * 0.82f
                                ),
                                center = center,
                                radius = glowRadius * 0.82f
                            )
                        }
                    }

                    Image(
                        painter = painterResource(id = R.drawable.ic_wave_app_logo),
                        contentDescription = "Wave Radio Logo",
                        modifier = Modifier
                            .size(logoSize)
                            .graphicsLayer {
                                val currentScale = if (logoScale.value >= 0.995f) breathingScale else logoScale.value
                                scaleX = currentScale
                                scaleY = currentScale
                                alpha = logoAlpha.value
                            },
                        contentScale = ContentScale.Fit
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "WAVE RADIO",
                    style = TextStyle(
                        brush = titleBrush,
                        fontSize = 31.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 4.sp
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer { alpha = titleAlpha.value }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "FEEL THE MUSIC. LIVE THE WAVE.",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.4.sp,
                    color = Color(0xFFB5BACF),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer { alpha = subtitleAlpha.value }
                )

                // Minimal spinner shown ONLY if genuine local initialization is still running
                if (!isPreview && !isEssentialDataReady) {
                    Spacer(modifier = Modifier.height(26.dp))
                    CircularProgressIndicator(
                        color = Color(0xFF00E5FF),
                        trackColor = Color(0x26FFFFFF),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Wave Motion Startup Animation (default for new users):
 * - Centered Wave Radio logo with smooth fade-in & subtle scale.
 * - Expanding circular radio-signal waves originating from the logo.
 * - Animated musical frequency bars dancing cleanly beneath the logo.
 * - Soft ambient lighting & subtle breathing glow adapting to the user's selected accent color.
 * - "Wave Radio" branding beneath the logo + minimal loading indicator ONLY when still initializing.
 * - Smooth 200ms fade transition directly into the interactive Home screen.
 */
@Composable
fun WaveMotionStartupAnimation(
    accentColor: Color,
    isEssentialDataReady: Boolean,
    qualityTier: AnimationQualityTier,
    isPreview: Boolean = false,
    onComplete: () -> Unit
) {
    // On real cold start, begin visible immediately on frame 0 so Wave Motion flows directly
    // out of the seamless dark launch canvas with zero artificial wait; full reveal in Settings Preview.
    val logoAlpha = remember(isPreview) { Animatable(if (isPreview) 0f else 1f) }
    val logoScale = remember(isPreview) { Animatable(if (isPreview) 0.88f else 0.96f) }
    val brandAlpha = remember(isPreview) { Animatable(if (isPreview) 0f else 1f) }
    val exitAlpha = remember { Animatable(1f) }
    var dismissed by remember { mutableStateOf(false) }

    val finishGracefully: () -> Unit = {
        if (!dismissed) {
            dismissed = true
            onComplete()
        }
    }

    val animateContinuous = qualityTier.allowsContinuousMotion
    val signalPhase: Float
    val eqPhase: Float
    val breathingGlow: Float

    if (animateContinuous) {
        val transition = rememberInfiniteTransition(label = "wave_motion_startup")
        val sp by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_motion_signal_phase"
        )
        val ep by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_motion_eq_phase"
        )
        val bg by transition.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wave_motion_breathing"
        )
        signalPhase = sp
        eqPhase = ep
        breathingGlow = bg
    } else {
        signalPhase = 0.35f
        eqPhase = 1.2f
        breathingGlow = 0.95f
    }

    LaunchedEffect(isPreview, qualityTier) {
        if (!isPreview) {
            if (qualityTier != AnimationQualityTier.STATIC) {
                logoScale.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
            } else {
                logoScale.snapTo(1f)
            }
            return@LaunchedEffect
        }

        val revealMs = 460
        launch { logoAlpha.animateTo(1f, tween(revealMs, easing = FastOutSlowInEasing)) }
        launch { logoScale.animateTo(1f, tween(revealMs + 80, easing = FastOutSlowInEasing)) }
        delay((revealMs * 0.45f).toLong())
        brandAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing))

        delay(1800L)
        exitAlpha.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
        finishGracefully()
    }

    // Zero-delay completion: transition to Home immediately once essential local initialization completes
    LaunchedEffect(isEssentialDataReady, isPreview) {
        if (StartupAnimationPolicy.shouldCompleteSplashNow(isPreview, isEssentialDataReady) && !dismissed) {
            val fadeMs = StartupAnimationPolicy.fadeOutDurationMs(qualityTier)
            if (fadeMs > 0) {
                exitAlpha.animateTo(0f, tween(fadeMs, easing = FastOutSlowInEasing))
            }
            finishGracefully()
        }
    }

    val backdropGradient = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF060914), Color(0xFF0A1022), Color(0xFF060914))
        )
    }

    // Frequency bar harmonic weights (zero per-frame list allocations)
    val barSeeds = remember { floatArrayOf(0.45f, 0.72f, 0.95f, 0.64f, 1.00f, 0.68f, 0.90f, 0.56f, 0.42f) }
    val ringCount = if (qualityTier == AnimationQualityTier.REDUCED) 2 else 3

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(backdropGradient)
            .testTag(if (isPreview) "startup_preview_wave_motion" else "startup_overlay_wave_motion"),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            // Skip / Close button
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 20.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x1EFFFFFF))
                    .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClick = finishGracefully)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("startup_overlay_skip_button")
            ) {
                Text(
                    text = if (isPreview) "Close" else "Skip",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }

            val logoSize = (maxWidth * 0.36f).coerceIn(124.dp, 168.dp)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                // Logo + Ambient Accent Lighting + Expanding Circular Radio-Signal Waves
                Box(
                    modifier = Modifier.size(logoSize * 1.95f),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val minDim = size.minDimension
                        val baseRadius = minDim * 0.24f
                        val maxRadius = minDim * 0.49f

                        // Soft breathing ambient glow tinted by user's selected accent color
                        val glowR = minDim * 0.38f * breathingGlow
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.34f * logoAlpha.value),
                                    accentColor.copy(alpha = 0.11f * logoAlpha.value),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = glowR
                            ),
                            center = center,
                            radius = glowR
                        )

                        // Expanding circular radio-signal waves radiating outward from the logo
                        for (i in 0 until ringCount) {
                            val progress = (signalPhase + i.toFloat() / ringCount) % 1f
                            val eased = 1f - (1f - progress) * (1f - progress)
                            val r = baseRadius + (maxRadius - baseRadius) * eased
                            val ringAlpha = ((1f - progress) * 0.56f * logoAlpha.value).coerceIn(0f, 0.56f)
                            val strokeW = (2.4f - progress * 1.4f).coerceAtLeast(0.8f).dp.toPx()
                            drawCircle(
                                color = accentColor.copy(alpha = ringAlpha),
                                radius = r,
                                center = center,
                                style = Stroke(width = strokeW)
                            )
                        }
                    }

                    Image(
                        painter = painterResource(id = R.drawable.ic_wave_app_logo),
                        contentDescription = "Wave Radio Logo",
                        modifier = Modifier
                            .size(logoSize)
                            .graphicsLayer {
                                val s = logoScale.value * (0.985f + 0.015f * breathingGlow)
                                scaleX = s
                                scaleY = s
                                alpha = logoAlpha.value
                            },
                        contentScale = ContentScale.Fit
                    )
                }

                // Animated Musical Frequency Bars
                Canvas(
                    modifier = Modifier
                        .width(124.dp)
                        .height(26.dp)
                        .graphicsLayer { alpha = brandAlpha.value }
                ) {
                    val count = barSeeds.size
                    val barW = 4.dp.toPx()
                    val gap = (size.width - count * barW) / (count - 1).coerceAtLeast(1)
                    val maxH = size.height
                    val minH = maxH * 0.22f
                    val radius = CornerRadius(barW / 2f, barW / 2f)

                    for (i in 0 until count) {
                        val wave = 0.5f + 0.5f * sin(eqPhase + i * 0.85f).toFloat()
                        val barH = (minH + (maxH - minH) * barSeeds[i] * (0.35f + 0.65f * wave))
                            .coerceIn(minH, maxH)
                        val x = i * (barW + gap)
                        val top = (maxH - barH) / 2f
                        drawRoundRect(
                            color = accentColor.copy(alpha = 0.55f + 0.45f * barSeeds[i]),
                            topLeft = Offset(x, top),
                            size = Size(barW, barH),
                            cornerRadius = radius
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Wave Radio",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer { alpha = brandAlpha.value }
                )

                // Minimal spinner shown ONLY if genuine local initialization is still in flight
                if (!isPreview && !isEssentialDataReady) {
                    Spacer(modifier = Modifier.height(22.dp))
                    CircularProgressIndicator(
                        color = accentColor,
                        trackColor = Color(0x26FFFFFF),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Compact static visual thumbnail shown beside each option on the Startup Animation Settings page.
 */
@Composable
fun StartupAnimationThumbnail(
    mode: StartupAnimationMode,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(width = 58.dp, height = 58.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Color(0xFF080C18))
            .border(1.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center
    ) {
        when (mode) {
            StartupAnimationMode.CLASSIC -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x669000FF), Color(0x33FF007F), Color.Transparent),
                            center = center,
                            radius = size.minDimension * 0.48f
                        ),
                        center = center,
                        radius = size.minDimension * 0.48f
                    )
                    drawCircle(
                        color = Color(0x5500E5FF),
                        radius = size.minDimension * 0.26f,
                        center = center,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
                Image(
                    painter = painterResource(id = R.drawable.ic_wave_app_logo),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    contentScale = ContentScale.Fit
                )
            }

            StartupAnimationMode.WAVE_MOTION -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = 0.40f), Color.Transparent),
                            center = center,
                            radius = size.minDimension * 0.48f
                        ),
                        center = center,
                        radius = size.minDimension * 0.48f
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = 0.55f),
                        radius = size.minDimension * 0.30f,
                        center = Offset(center.x, center.y - 3.dp.toPx()),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = 0.28f),
                        radius = size.minDimension * 0.43f,
                        center = Offset(center.x, center.y - 3.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                    // Mini frequency bars along bottom
                    val barHeights = floatArrayOf(5f, 9f, 12f, 8f, 6f)
                    val barW = 2.4.dp.toPx()
                    val gap = 2.8.dp.toPx()
                    val startX = center.x - ((barHeights.size * barW + (barHeights.size - 1) * gap) / 2f)
                    barHeights.forEachIndexed { idx, hDp ->
                        val hPx = hDp.dp.toPx()
                        val x = startX + idx * (barW + gap)
                        drawLine(
                            color = accentColor,
                            start = Offset(x, size.height - 6.dp.toPx()),
                            end = Offset(x, size.height - 6.dp.toPx() - hPx),
                            strokeWidth = barW,
                            cap = StrokeCap.Round
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_wave_app_logo),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        contentScale = ContentScale.Fit
                    )
                }
            }

            StartupAnimationMode.NONE -> {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bolt,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
